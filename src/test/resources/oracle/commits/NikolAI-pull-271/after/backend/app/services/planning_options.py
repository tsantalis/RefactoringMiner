"""The choices shown before or after a planning session starts (US-21, #246/#247).

GitHub is read after the route's access check and short database block. A repository whose GitHub
read fails is marked ``failed`` while the others still appear, the same as the Brainstorm list. A
brainstorm issue already in an active planning session carries that planning session's id, and the
team's planning sessions are listed with their state and driver so a teammate can continue one.
"""

# AI contribution: 50%

import logging
from collections.abc import Mapping, Sequence
from typing import Any
from uuid import UUID

from githubkit.exception import GitHubException
from psycopg import AsyncConnection
from psycopg.rows import DictRow
from pydantic import ValidationError

from app.core.config import ConfigurationError, Settings
from app.db.models.planning_sessions import (
    PlanningDriver,
    PlanningIssue,
    PlanningMilestone,
    PlanningSessionOptions,
    PlanningSessionRepositoryOptions,
    PlanningSessionSummary,
)
from app.db.repositories.courses import team_project_requirements, team_repository_names
from app.db.repositories.feedback import find_repository
from app.db.repositories.planning_sessions import claimed_issue_numbers, team_planning_sessions
from app.db.steps import database_url, in_database
from app.github.brainstorm_issues import (
    BrainstormIssue,
    all_open_on_github,
    list_open_brainstorm_issues,
)
from app.github.client import repository_client
from app.github.planning_inputs import list_open_milestones

logger = logging.getLogger(__name__)


async def options_scope(
    connection: AsyncConnection[DictRow], team_id: UUID
) -> tuple[list[str], bool, list[dict[str, Any]]]:
    """The team's repositories, project requirement flag and planning session rows."""
    names = await team_repository_names(connection, team_id)
    project = await team_project_requirements(connection, team_id)
    planning_sessions = await team_planning_sessions(connection, team_id)
    return names, bool(project.strip()), planning_sessions


async def planning_session_options(
    settings: Settings, team_id: UUID, scope: tuple[list[str], bool, list[dict[str, Any]]]
) -> PlanningSessionOptions:
    """The team's milestones, brainstorm issues and planning sessions."""
    names, has_project_requirements, planning_session_rows = scope
    repositories = [await _repository_options(settings, name, team_id) for name in names]
    return PlanningSessionOptions(
        repositories=repositories,
        has_project_requirements=has_project_requirements,
        planning_sessions=_planning_session_summaries(planning_session_rows),
    )


def _planning_session_summaries(rows: Sequence[Mapping[str, Any]]) -> list[PlanningSessionSummary]:
    """Turn the list query's rows into the summaries the dashboard renders."""
    return [
        PlanningSessionSummary(
            planning_session_id=row["id"],
            repository=str(row["repository"]),
            status=row["status"],
            driver=PlanningDriver(id=row["driver_id"], login=str(row["driver_login"])),
            milestone=PlanningMilestone(
                number=row["milestone_number"],
                title=str(row["milestone_title"]),
                due_on=row["milestone_due_on"],
            ),
            updated_at=row["updated_at"],
        )
        for row in rows
    ]


async def _repository_options(
    settings: Settings, full_name: str, team_id: UUID
) -> PlanningSessionRepositoryOptions:
    """One repository's choices; a GitHub failure is shown for this repository only."""
    owner, repo = full_name.split("/", 1)
    try:
        github = await repository_client(settings, owner, repo)
        async with github:
            milestones = await list_open_milestones(github, owner, repo)
            found = await list_open_brainstorm_issues(github, owner, repo)
    except (GitHubException, ConfigurationError, ValidationError) as error:
        logger.error("Could not read planning options of %s: %s", full_name, type(error).__name__)
        return PlanningSessionRepositoryOptions(full_name=full_name, status="failed")
    issues = await _claimed_issues(settings, team_id, full_name, found.issues)
    return PlanningSessionRepositoryOptions(
        full_name=full_name,
        status="listed",
        milestones=[PlanningMilestone(**item._asdict()) for item in milestones],
        brainstorm_issues=issues,
        more=found.more,
        all_url=all_open_on_github(full_name),
    )


async def _claimed_issues(
    settings: Settings, team_id: UUID, full_name: str, issues: Sequence[BrainstormIssue]
) -> list[PlanningIssue]:
    """Attach each issue's active claim, if another planning session already has it."""

    async def work(connection: AsyncConnection[DictRow]) -> list[PlanningIssue]:
        repository = await find_repository(connection, full_name)
        if repository is None or repository.team_id != team_id:
            return []
        claims = await claimed_issue_numbers(connection, [repository.id])
        return [
            PlanningIssue(
                number=item.number,
                title=item.title,
                url=item.url,
                planning_session_id=claims.get((repository.id, item.number)),
            )
            for item in issues
        ]

    return await in_database(database_url(settings), work)
