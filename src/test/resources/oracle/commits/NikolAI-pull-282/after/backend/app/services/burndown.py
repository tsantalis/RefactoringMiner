"""A milestone's burndown (#254, US-24, spec #234): record each open milestone's story points
once a day, and turn the snapshots into the chart the planning page shows.

``record_snapshots`` is the one function that records a day; ``run_burndown_worker`` calls it
from the server's background loop, next to the review worker. Story points are read with the
template reader of #252, and a milestone starts when ``milestone_span`` says it does, the same
rule suggested assignees use for capacity. GitHub is read outside the short database steps.
"""

# AI contribution: 50%

import asyncio
import datetime as dt
import logging
from collections.abc import Awaitable, Callable, Sequence
from functools import partial
from uuid import UUID

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from githubkit.exception import GitHubException
from psycopg import AsyncConnection
from psycopg.rows import DictRow
from pydantic import ValidationError

from app.core.config import ConfigurationError, Settings
from app.core.logging_config import log_safe_exception
from app.db.models.burndown import (
    Burndown,
    BurndownDay,
    IdealLine,
    MilestoneSnapshot,
    UnpointedStory,
)
from app.db.repositories.burndown_snapshots import save_snapshot
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.registrations import served_repositories
from app.db.steps import database_url, in_database
from app.github.client import repository_client
from app.github.planning_inputs import (
    MilestoneDates,
    list_milestone_dates,
    list_open_milestones,
)
from app.github.story_sections import read_story_points
from app.github.user_stories import TooManyUserStoriesError, UserStory, list_user_stories
from app.services.milestone_dates import milestone_span

logger = logging.getLogger(__name__)


def milestone_snapshot(
    milestone: MilestoneDates, milestones: Sequence[MilestoneDates], stories: Sequence[UserStory]
) -> MilestoneSnapshot:
    """The milestone's points today: closed stories count toward the total, not the open
    points, and a story without points counts toward neither but is listed."""
    span = milestone_span(milestone, milestones)
    points = {story.number: read_story_points(story.body) for story in stories}
    return MilestoneSnapshot(
        milestone_number=milestone.number,
        milestone_title=milestone.title,
        starts_at=None if span is None else span.start,
        due_at=None if span is None else span.due,
        open_points=sum(points[story.number] or 0 for story in stories if story.state == "open"),
        total_points=sum(value or 0 for value in points.values()),
        story_points=points,
        unpointed=[
            UnpointedStory(number=story.number, title=story.title, url=story.url, state=story.state)
            for story in stories
            if points[story.number] is None
        ],
    )


async def _read_snapshots(
    github: GitHub[AppInstallationAuthStrategy], repository: RegisteredRepository
) -> list[MilestoneSnapshot]:
    """A snapshot of each open milestone; one with too many stories to list is left out."""
    owner, repo = repository.owner_and_name
    open_milestones = await list_open_milestones(github, owner, repo)
    open_numbers = {milestone.number for milestone in open_milestones}
    milestones = await list_milestone_dates(github, owner, repo)
    snapshots: list[MilestoneSnapshot] = []
    for milestone in milestones:
        if milestone.number not in open_numbers:
            continue
        try:
            stories = await list_user_stories(
                github, owner, repo, milestone_number=milestone.number
            )
        except TooManyUserStoriesError:
            logger.warning(
                "Milestone %s of %s has too many user stories for a burndown",
                milestone.number,
                repository.full_name,
            )
            continue
        snapshots.append(milestone_snapshot(milestone, milestones, stories))
    return snapshots


async def _snapshots_of(
    settings: Settings, repository: RegisteredRepository
) -> list[MilestoneSnapshot] | None:
    """The repository's snapshots from GitHub, or None, logged, when GitHub can't be read."""
    try:
        github = await repository_client(settings, *repository.owner_and_name)
        async with github:
            return await _read_snapshots(github, repository)
    except (GitHubException, ConfigurationError, ValidationError) as error:
        logger.error(
            "Could not record the burndown of %s: %s", repository.full_name, type(error).__name__
        )
        return None


async def record_snapshots(settings: Settings, on: dt.date) -> None:
    """Record the day ``on`` for every open milestone of every repository NikolAI serves.

    A repository GitHub can't be read for is skipped, so the others are still recorded; running
    again the same day replaces that day's snapshots.

    Raises:
        DatabaseStepError: the database can't be reached.
    """
    url = database_url(settings)
    for repository in await in_database(url, served_repositories):
        snapshots = await _snapshots_of(settings, repository)
        if snapshots is None:
            continue
        await in_database(
            url, partial(_save_all, repository_id=repository.id, on=on, snapshots=snapshots)
        )


async def _save_all(
    connection: AsyncConnection[DictRow],
    *,
    repository_id: UUID,
    on: dt.date,
    snapshots: Sequence[MilestoneSnapshot],
) -> None:
    """Store one repository's snapshots of the day together."""
    async with connection.transaction():
        for snapshot in snapshots:
            await save_snapshot(connection, repository_id, on, snapshot)


def _utc_today() -> dt.date:
    return dt.datetime.now(dt.UTC).date()


async def run_burndown_worker(
    settings: Settings,
    *,
    today: Callable[[], dt.date] = _utc_today,
    sleep: Callable[[float], Awaitable[None]] = asyncio.sleep,
    record: Callable[[Settings, dt.date], Awaitable[None]] = record_snapshots,
) -> None:
    """Record each UTC day once, at the first check after it starts; a failed day is tried again
    at the next check. Tests pass ``today``, ``sleep`` and ``record`` to drive the loop."""
    recorded: dt.date | None = None
    while True:
        day = today()
        if day != recorded:
            try:
                await record(settings, day)
                recorded = day
            except Exception as error:
                log_safe_exception(logger, "Burndown snapshot of %s failed", day, error=error)
        await sleep(settings.burndown_poll_seconds)


def _days(snapshots: Sequence[tuple[dt.date, MilestoneSnapshot]]) -> list[BurndownDay]:
    """Each snapshot as a day, with the scope added since the one before it."""
    days: list[BurndownDay] = []
    previous: MilestoneSnapshot | None = None
    for date, snapshot in snapshots:
        stories = snapshot.story_points
        added = [] if previous is None else sorted(set(stories) - set(previous.story_points))
        days.append(
            BurndownDay(
                date=date,
                open_points=snapshot.open_points,
                total_points=snapshot.total_points,
                added_points=sum(stories[number] or 0 for number in added),
                added_stories=added,
            )
        )
        previous = snapshot
    return days


def burndown(
    milestone_number: int, snapshots: Sequence[tuple[dt.date, MilestoneSnapshot]]
) -> Burndown:
    """The milestone's burndown from its snapshots, oldest first. The title, dates and stories
    without points are the latest day's; the ideal line starts at the first day's total."""
    if not snapshots:
        return Burndown(
            milestone_number=milestone_number,
            milestone_title=None,
            days=[],
            ideal=None,
            unpointed=[],
        )
    latest = snapshots[-1][1]
    ideal = None
    if latest.starts_at is not None and latest.due_at is not None:
        ideal = IdealLine(
            start=latest.starts_at.astimezone(dt.UTC).date(),
            due=latest.due_at.astimezone(dt.UTC).date(),
            points=snapshots[0][1].total_points,
        )
    return Burndown(
        milestone_number=milestone_number,
        milestone_title=latest.milestone_title,
        days=_days(snapshots),
        ideal=ideal,
        unpointed=latest.unpointed,
    )
