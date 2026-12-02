"""Starting and resuming a planning session (US-21, #246).

Claims are created here, where the requested brainstorm issues are known. The partial unique
index in the database decides who holds an issue; this service only reads the winner when it
refuses a second claim, so two students cannot start two open planning sessions over the same idea.
"""

# AI contribution: 50%

from collections.abc import Sequence
from dataclasses import replace
from datetime import datetime
from typing import Any
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.rows import DictRow

from app.core.config import Settings
from app.db.models.planning_sessions import PlanningMilestone, PlanningSessionView
from app.db.models.users import User
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.issues import stored_issue, upsert_issue
from app.db.repositories.planning_sessions import (
    IssueAlreadyClaimedError,
    active_claims,
    claimed_issue_ids,
    create_with_claims,
    planning_session_milestone,
    repository_of,
)
from app.db.steps import database_url, in_database
from app.github.payloads import Issue
from app.providers.base import LLMProvider
from app.services.planning_rounds import (
    PlanningError,
    PlanningInputs,
    read_inputs,
    read_view,
    valid_issues,
    write_round,
)


async def _claim(
    settings: Settings,
    repository: RegisteredRepository,
    milestone_number: int,
    milestone_title: str,
    milestone_due_on: datetime | None,
    issues: Sequence[Issue],
    user: User,
) -> tuple[UUID, bool, dict[str, Any] | None]:
    """Return the planning session id, whether it was resumed, and its new first round."""

    async def work(
        connection: AsyncConnection[DictRow],
    ) -> tuple[UUID, bool, dict[str, Any] | None]:
        issue_ids = [
            await upsert_issue(connection, repository.id, stored_issue(issue)) for issue in issues
        ]
        claims = await active_claims(connection, issue_ids)
        claimants = set(claims.values())
        # Only a request for exactly the issues an existing planning session holds resumes it. A
        # different set containing one taken issue must name that planning session instead of
        # silently starting a new interview that could never claim that issue.
        if len(claims) == len(issue_ids) and len(claimants) == 1:
            found = claimants.pop()
            if (
                await repository_of(connection, found) == repository.id
                and await planning_session_milestone(connection, found) == milestone_number
                and await claimed_issue_ids(connection, found) == set(issue_ids)
            ):
                return found, True, None
        try:
            created, round_row = await create_with_claims(
                connection,
                repository_id=repository.id,
                milestone=PlanningMilestone(
                    number=milestone_number, title=milestone_title, due_on=milestone_due_on
                ),
                issue_ids=issue_ids,
                driver_id=user.id,
            )
        except IssueAlreadyClaimedError as error:
            raise PlanningError(
                "brainstorm_issue_taken",
                status=409,
                planning_session_id=str(error.planning_session_id),
            ) from error
        return created, False, round_row

    return await in_database(database_url(settings), work)


async def start(
    settings: Settings,
    repository: RegisteredRepository,
    user: User,
    inputs: PlanningInputs,
    milestone_number: int,
    numbers: Sequence[int],
    provider: LLMProvider | None,
) -> PlanningSessionView:
    """Start or resume a planning session, then write its first round."""
    milestone, read, failure = await read_inputs(
        settings, repository, inputs, milestone_number, numbers
    )
    issues = valid_issues(read.issues)
    planning_session_id, resumed, round_row = await _claim(
        settings,
        repository,
        milestone.number,
        milestone.title,
        milestone.due_on,
        issues,
        user,
    )
    if resumed:
        return await read_view(settings, repository, planning_session_id)
    if round_row is None:
        raise RuntimeError("A new planning session has no first round")
    return await write_round(
        settings,
        repository,
        planning_session_id,
        round_row,
        provider,
        replace(read, issues=issues),
        failure,
    )
