"""Read a planning session, save its answers and retry a failed round (#246).

The route opens the request connection and checks access; this service raises
:class:`PlanningError` for anything a student did wrong. Work after a model or GitHub call runs in
short database steps, so no connection is held while the network is waited on.
"""

# AI contribution: 50%

import logging
from datetime import UTC, datetime, timedelta
from typing import Any
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.errors import UniqueViolation
from psycopg.rows import DictRow

from app.agents.planning_session import CouldNotPlan
from app.core.config import Settings
from app.db.models.planning_sessions import PlanningSessionView
from app.db.models.users import User
from app.db.repositories.courses import team_course_requirements, team_project_requirements
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.planning_sessions import (
    create_running_round,
    find_planning_session,
    find_round,
    latest_round,
    mark_stale_rounds,
    next_round_number,
    planning_session_issues,
    repository_of,
    round_questions,
    running_round,
    save_answer,
)
from app.db.steps import database_url, in_database
from app.providers.base import LLMProvider
from app.services.planning_rounds import (
    AnswerInput,
    PlanningError,
    PlanningInputs,
    read_inputs,
    read_view,
    validated_answers,
    view,
    write_round,
)

logger = logging.getLogger(__name__)


async def answer(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    user: User,
    planning_session_id: UUID,
    number: int,
    answers: list[AnswerInput],
) -> PlanningSessionView:
    """Save the students' answers to one completed round."""
    if await repository_of(connection, planning_session_id) != repository.id:
        raise PlanningError("planning_session_not_found", status=404)
    round_row = await find_round(connection, planning_session_id, number)
    if round_row is None:
        raise PlanningError("round_not_found", status=404)
    if round_row["status"] != "completed":
        raise PlanningError("round_not_answerable", status=409)
    questions = await round_questions(connection, round_row["id"])
    for item in validated_answers(answers, questions):
        await save_answer(
            connection,
            question_id=item.question_id,
            answered_by=user.id,
            choice=item.choice,
            free_text=item.free_text.strip() if item.free_text else None,
        )
    return await view(settings, connection, repository, planning_session_id)


async def retry_context(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
    number: int,
) -> tuple[PlanningInputs | None, dict[str, Any]]:
    """Check the retry is allowed and collect what the next round needs from the database.

    ``None`` inputs mean a newer round is already being written and should be returned as it is.
    """
    row = await find_planning_session(connection, planning_session_id)
    if row is None or row["repository_id"] != repository.id:
        raise PlanningError("planning_session_not_found", status=404)
    await mark_stale_rounds(
        connection,
        datetime.now(UTC) - timedelta(seconds=settings.planning_round_stale_seconds),
        planning_session_id,
    )
    round_row = await find_round(connection, planning_session_id, number)
    latest = await latest_round(connection, planning_session_id)
    if round_row is None:
        raise PlanningError("planning_session_not_found", status=404)
    if round_row["status"] not in ("failed", "interrupted"):
        raise PlanningError("round_not_retryable", status=409)
    if latest is None or latest["number"] < number:
        raise PlanningError("round_not_retryable", status=409)
    if latest["number"] > number:
        if latest["status"] != "running":
            raise PlanningError("round_not_retryable", status=409)
        # A second submit must see the round already being written, not start another one.
        return None, {"planning_session_id": planning_session_id}
    numbers = [
        item["number"] for item in await planning_session_issues(connection, planning_session_id)
    ]
    inputs = PlanningInputs(
        project=await team_project_requirements(connection, repository.team_id),
        course=await team_course_requirements(connection, repository.team_id),
    )
    return inputs, {
        "planning_session_id": planning_session_id,
        "milestone_number": row["milestone_number"],
        "issue_numbers": numbers,
    }


async def _next_round(
    settings: Settings, planning_session_id: UUID, user_id: UUID
) -> dict[str, Any] | None:
    """The new running round, or None when another submit already made one."""

    async def work(connection: AsyncConnection[DictRow]) -> dict[str, Any] | None:
        if await running_round(connection, planning_session_id) is not None:
            return None
        try:
            return await create_running_round(
                connection,
                planning_session_id,
                await next_round_number(connection, planning_session_id),
                user_id,
            )
        except UniqueViolation:
            return None

    return await in_database(database_url(settings), work)


def _stored_failure(error: PlanningError) -> CouldNotPlan:
    """The round reason when GitHub's inputs moved on since the first write."""
    if error.code == CouldNotPlan.MILESTONE_CLOSED.value:
        return CouldNotPlan.MILESTONE_CLOSED
    return CouldNotPlan.GITHUB_UNAVAILABLE


async def retry(
    settings: Settings,
    repository: RegisteredRepository,
    user: User,
    inputs: PlanningInputs | None,
    details: dict[str, Any],
    provider: LLMProvider | None,
) -> PlanningSessionView:
    """Write a failed or interrupted round again, returning a running one to a second submit."""
    planning_session_id = details["planning_session_id"]
    if inputs is None:
        return await read_view(settings, repository, planning_session_id)
    round_row = await _next_round(settings, planning_session_id, user.id)
    if round_row is None:
        return await read_view(settings, repository, planning_session_id)
    try:
        _, current, failure = await read_inputs(
            settings, repository, inputs, details["milestone_number"], details["issue_numbers"]
        )
    except PlanningError as error:
        # A repository that moved on must not stop an interview; store why it failed.
        logger.warning(
            "Could not read planning inputs for %s (planning session %s): %s",
            repository.full_name,
            planning_session_id,
            error.code,
        )
        current, failure = inputs, _stored_failure(error)
    return await write_round(
        settings,
        repository,
        planning_session_id,
        round_row,
        provider,
        current,
        failure,
    )
