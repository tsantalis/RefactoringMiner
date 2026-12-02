"""List a milestone's user stories with their estimates, suggest the empty ones and write what
the student confirms (#252, #253, US-23, ADR 0004).

Estimates live in the story's issue text, read and written only through
``app.github.story_sections``. A suggestion is stored before anything is written, and writing
needs the student's confirm: the issue is read again just before, and only fields still empty
are written. The values written are then set on the Projects boards the App can reach, and the
rest are kept for the student to copy (#253). GitHub and the model are called outside short
database steps.
"""

# AI contribution: 50%

import logging
from collections.abc import Awaitable, Callable, Mapping, Sequence
from datetime import UTC, datetime, timedelta
from typing import Any

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from githubkit.exception import GitHubException, RequestFailed
from psycopg import AsyncConnection
from psycopg.rows import DictRow
from pydantic import ValidationError

from app.agents.fill_in import FillInAgent, fill_in_prompt, parse_fill_in
from app.core.config import ConfigurationError, Settings
from app.core.logging_config import log_safe_exception
from app.db.models.fill_in import FillInView, MilestoneStories, StoryEstimatesView
from app.db.models.users import User
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.story_fill_ins import (
    FillInRun,
    find_fill_ins,
    mark_stale_fill_ins,
    save_fill_in_failure,
    save_suggestion,
    save_written,
    start_fill_in,
    start_writing,
    stop_writing,
)
from app.db.steps import DatabaseStepError, database_url, in_database
from app.github.client import repository_client
from app.github.comments import issue_url
from app.github.payloads import Issue
from app.github.planning_writes import update_issue_body
from app.github.project_board import BoardEstimates, copy_all, set_board_estimates
from app.github.story_sections import (
    EmptyFields,
    EstimateValues,
    WrittenEstimates,
    read_estimates,
    single_values,
    write_estimates,
)
from app.github.user_stories import (
    TooManyUserStoriesError,
    UserStory,
    is_user_story_issue,
    list_user_stories,
    read_issue,
)
from app.providers.base import LLMProvider
from app.services.planning_agent import ask_planning_agent
from app.services.planning_rounds import FAILURE_REASONS, CannotAskError, PlanningError

logger = logging.getLogger(__name__)

_NOT_FOUND = 404


def _fill_in_view(row: Mapping[str, Any] | None) -> FillInView | None:
    if row is None:
        return None
    return FillInView.model_validate(row, from_attributes=False)


def story_view(story: UserStory, row: Mapping[str, Any] | None) -> StoryEstimatesView:
    """A story as the dashboard shows it: its estimates now and its latest fill-in."""
    estimates = read_estimates(story.body)
    return StoryEstimatesView(
        number=story.number,
        title=story.title,
        url=story.url,
        state=story.state,
        estimates=estimates,
        empty=estimates.empty_fields(),
        fill_in=_fill_in_view(row),
    )


async def on_github[T](
    settings: Settings,
    repository: RegisteredRepository,
    what: str,
    step: Callable[[GitHub[AppInstallationAuthStrategy], str, str], Awaitable[T]],
) -> T:
    """Run ``step`` with the App's client for the repository; a failure is a clean 503.

    ``what`` says what the step was doing, for the log.
    """
    owner, repo = repository.owner_and_name
    try:
        github = await repository_client(settings, owner, repo)
        async with github:
            return await step(github, owner, repo)
    except (GitHubException, ConfigurationError, ValidationError) as error:
        logger.error("Could not %s of %s: %s", what, repository.full_name, type(error).__name__)
        raise PlanningError("github_unavailable", status=503) from None


async def stored_fill_ins(
    settings: Settings, repository: RegisteredRepository, numbers: Sequence[int]
) -> dict[int, dict[str, Any]]:
    """The latest fill-in of each story, after marking the interrupted ones."""

    async def read(connection: AsyncConnection[DictRow]) -> dict[int, dict[str, Any]]:
        older_than = datetime.now(UTC) - timedelta(seconds=settings.planning_round_stale_seconds)
        await mark_stale_fill_ins(connection, repository.id, older_than)
        return await find_fill_ins(connection, repository.id, numbers)

    return await in_database(database_url(settings), read)


async def milestone_stories(
    settings: Settings, repository: RegisteredRepository, milestone_number: int
) -> MilestoneStories:
    """The milestone's user stories with their estimates and latest fill-ins."""
    try:
        stories = await on_github(
            settings,
            repository,
            f"list the user stories of milestone {milestone_number}",
            lambda github, owner, repo: list_user_stories(
                github, owner, repo, milestone_number=milestone_number
            ),
        )
    except TooManyUserStoriesError:
        raise PlanningError(
            "too_many_stories",
            status=409,
            message="This milestone has too many user stories to list.",
        ) from None
    rows = await stored_fill_ins(settings, repository, [story.number for story in stories])
    return MilestoneStories(
        stories=[story_view(story, rows.get(story.number)) for story in stories]
    )


async def _read_story(
    github: GitHub[AppInstallationAuthStrategy],
    repository: RegisteredRepository,
    issue_number: int,
) -> UserStory:
    """The user story as GitHub has it now; 404 when the issue is missing or not a story."""
    owner, repo = repository.owner_and_name
    try:
        issue: Issue | None = await read_issue(github, owner, repo, issue_number)
    except RequestFailed as error:
        if error.response.status_code != _NOT_FOUND:
            raise
        issue = None
    if issue is None or not is_user_story_issue(issue):
        raise PlanningError("story_not_found", status=404)
    url = issue_url(repository.full_name, issue.number)
    return UserStory(issue.number, issue.title, issue.body or "", url, issue.state)


async def read_story(
    settings: Settings, repository: RegisteredRepository, issue_number: int
) -> UserStory:
    """The user story as GitHub has it now; 404 when the issue is missing or not a story."""
    return await on_github(
        settings,
        repository,
        f"read user story #{issue_number}",
        lambda github, _owner, _repo: _read_story(github, repository, issue_number),
    )


async def _suggest(
    settings: Settings,
    repository: RegisteredRepository,
    story: UserStory,
    empty: EmptyFields,
    provider: LLMProvider | None,
    started_at: datetime,
) -> None:
    """Ask the fill-in agent and store its validated suggestion, or why there is none.

    ``started_at`` names this run, so a late answer to an interrupted one is never stored.
    """
    url = database_url(settings)
    run = FillInRun(repository.id, story.number, started_at)
    try:
        values = await ask_planning_agent(
            provider,
            FillInAgent,
            fill_in_prompt(story.title, story.body, empty),
            lambda content: parse_fill_in(content, empty),
            "Fill-in",
            (repository, f"story #{story.number}"),
        )
    except CannotAskError as error:
        code = error.code
        await in_database(
            url,
            lambda connection: save_fill_in_failure(
                connection, run, code.value, FAILURE_REASONS[code]
            ),
        )
        return
    await in_database(url, lambda connection: save_suggestion(connection, run, values))


def _fields_to_fill(story: UserStory) -> EmptyFields:
    """The story's empty fields, or a refusal that says why there is nothing to suggest."""
    empty = read_estimates(story.body).empty_fields()
    if not empty.nothing():
        return empty
    if empty.tasks_too_long:
        raise PlanningError(
            "task_too_long",
            status=409,
            message=(
                "A task without an ideal time is too long for NikolAI to suggest one. "
                "Add its time on GitHub."
            ),
        )
    raise PlanningError(
        "nothing_to_fill",
        status=409,
        message="Every estimate of this story is filled in already.",
    )


async def fill_in_story(
    settings: Settings,
    repository: RegisteredRepository,
    user: User,
    issue_number: int,
    provider: LLMProvider | None,
) -> StoryEstimatesView:
    """Suggest values for the story's empty fields and store them; nothing reaches GitHub.

    A second click while a suggestion is being written returns that one instead of asking the
    model again.
    """
    story = await read_story(settings, repository, issue_number)
    empty = _fields_to_fill(story)

    async def start(connection: AsyncConnection[DictRow]) -> datetime | None:
        return await start_fill_in(connection, repository.id, issue_number, user.id)

    await stored_fill_ins(settings, repository, [issue_number])
    started_at = await in_database(database_url(settings), start)
    if started_at is not None:
        await _suggest(settings, repository, story, empty, provider, started_at)
    rows = await stored_fill_ins(settings, repository, [issue_number])
    return story_view(story, rows.get(issue_number))


def _fields(values: EstimateValues) -> str:
    """The fields that hold a value, for the log: names and a task count, never the text."""
    names: list[str] = list(single_values(values))
    if values.tasks:
        names.append(f"{len(values.tasks)} task time(s)")
    return ", ".join(names)


async def _set_on_boards(
    github: GitHub[AppInstallationAuthStrategy],
    repository: RegisteredRepository,
    issue_number: int,
    values: EstimateValues,
) -> BoardEstimates:
    """Set the written values on the story's Projects boards; the issue text has them already,
    so a board GitHub won't show or set is values to copy, never a failed confirm."""
    owner, repo = repository.owner_and_name
    try:
        board = await set_board_estimates(github, owner, repo, issue_number, values)
    except (GitHubException, ValidationError) as error:
        logger.warning(
            "Could not read the Projects boards of %s#%d: %s",
            repository.full_name,
            issue_number,
            type(error).__name__,
        )
        return copy_all(values)
    for outcome in board.boards:
        logger.info(
            "Set %s on a Projects board of %s#%d; kept as the board had them: %s",
            ", ".join(outcome.written) or "nothing",
            repository.full_name,
            issue_number,
            ", ".join(outcome.kept) or "none",
        )
    if board.reason is not None:
        logger.info(
            "Values of %s#%d left to copy onto a board: %s",
            repository.full_name,
            issue_number,
            board.reason,
        )
    return board


async def _write(
    settings: Settings,
    repository: RegisteredRepository,
    issue_number: int,
    values: EstimateValues,
) -> tuple[UserStory, WrittenEstimates, BoardEstimates]:
    """Read the story again and write the values into the fields still empty, then onto its
    boards, in one client.

    Someone may have filled a field since the suggestion; that field keeps their value.
    """

    async def write(
        github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str
    ) -> tuple[UserStory, WrittenEstimates, BoardEstimates]:
        story = await _read_story(github, repository, issue_number)
        result = write_estimates(story.body, values)
        if result.body != story.body:
            await update_issue_body(github, owner, repo, issue_number, result.body)
            logger.info(
                "Wrote confirmed estimates into %s#%d (%s); kept out as filled: %s",
                repository.full_name,
                issue_number,
                _fields(result.written),
                _fields(result.kept) or "none",
            )
        board = await _set_on_boards(github, repository, issue_number, result.written)
        return story, result, board

    return await on_github(
        settings, repository, f"write the estimates of user story #{issue_number}", write
    )


async def _record_written(
    settings: Settings,
    repository: RegisteredRepository,
    issue_number: int,
    written: tuple[WrittenEstimates, BoardEstimates],
    user: User,
) -> None:
    """Record what the confirm wrote; GitHub already has it, so a failure here says so."""
    result, board = written
    try:
        await in_database(
            database_url(settings),
            lambda connection: save_written(
                connection, repository.id, issue_number, result, board, user.id
            ),
        )
    except DatabaseStepError as error:
        log_safe_exception(
            logger,
            "Could not record the estimates written into %s#%d",
            repository.full_name,
            issue_number,
            error=error,
        )
        raise PlanningError(
            "database_unavailable",
            status=503,
            message=(
                "NikolAI couldn't record what it wrote. The values may already be on GitHub: "
                "load the stories again before filling in this story."
            ),
        ) from None


async def confirm_fill_in(
    settings: Settings,
    repository: RegisteredRepository,
    user: User,
    issue_number: int,
    values: EstimateValues,
) -> StoryEstimatesView:
    """Write the values the student confirmed, only into fields still empty on GitHub.

    The story's suggestion is claimed first, so a second confirm can't write too; a write
    GitHub refuses hands it back for another try.
    """
    if not _fields(values):
        raise PlanningError(
            "nothing_to_write", status=409, message="Choose at least one value to write."
        )
    url = database_url(settings)

    async def claim(connection: AsyncConnection[DictRow]) -> bool:
        return await start_writing(connection, repository.id, issue_number)

    await stored_fill_ins(settings, repository, [issue_number])
    if not await in_database(url, claim):
        raise PlanningError(
            "fill_in_not_confirmable",
            status=409,
            message="There is no suggestion to write any more. Load the stories again.",
        )
    try:
        story, result, board = await _write(settings, repository, issue_number, values)
    except PlanningError:
        await in_database(
            url, lambda connection: stop_writing(connection, repository.id, issue_number)
        )
        raise
    await _record_written(settings, repository, issue_number, (result, board), user)
    rows = await stored_fill_ins(settings, repository, [issue_number])
    return story_view(story._replace(body=result.body), rows.get(issue_number))
