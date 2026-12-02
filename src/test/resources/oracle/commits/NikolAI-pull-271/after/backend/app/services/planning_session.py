"""Read, share, answer and retry a planning session (#246, #247).

The route opens the request connection and checks access; this service raises
:class:`PlanningError` for anything a student did wrong. Work after a model or GitHub call runs in
short database steps, so no connection is held while the network is waited on.
"""

# AI contribution: 50%

import logging
from collections.abc import Mapping, Sequence
from typing import Any
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.errors import UniqueViolation
from psycopg.rows import DictRow

from app.agents.planning_session import CouldNotPlan
from app.core.config import Settings
from app.db.models.planning_sessions import (
    ABANDONED_PLANNING_SESSION_STATUS,
    INTERVIEWING_PLANNING_SESSION_STATUS,
    PlanningSessionView,
)
from app.db.models.users import User
from app.db.repositories.courses import team_course_requirements, team_project_requirements
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.planning_sessions import (
    abandon_planning_session,
    answered_questions,
    create_running_round,
    find_planning_session,
    find_round,
    latest_round,
    next_round_number,
    planning_session_issues,
    round_answers,
    round_questions,
    running_round,
    save_answer,
    set_driver,
)
from app.db.steps import database_url, in_database
from app.providers.base import LLMProvider
from app.services.planning_rounds import (
    AnswerInput,
    PlanningError,
    PlanningInputs,
    mark_stale_planning_rounds,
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
    await _writable_planning_session(connection, repository, planning_session_id)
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


async def _owned_planning_session(
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
) -> dict[str, Any]:
    """The planning session in this repository, or a clean 404 for a foreign or unknown id."""
    row = await find_planning_session(connection, planning_session_id)
    if row is None or row["repository_id"] != repository.id:
        raise PlanningError("planning_session_not_found", status=404)
    return row


async def _writable_planning_session(
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
) -> dict[str, Any]:
    """An owned planning session that has not been abandoned."""
    row = await _owned_planning_session(connection, repository, planning_session_id)
    if row["status"] == ABANDONED_PLANNING_SESSION_STATUS:
        raise PlanningError("planning_session_abandoned", status=409)
    return row


async def _round_inputs(
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    row: Mapping[str, Any],
) -> tuple[PlanningInputs, dict[str, Any]]:
    """The grounded inputs and round details shared by a next round and a retry."""
    numbers = [item["number"] for item in await planning_session_issues(connection, row["id"])]
    inputs = PlanningInputs(
        project=await team_project_requirements(connection, repository.team_id),
        course=await team_course_requirements(connection, repository.team_id),
    )
    details = {
        "planning_session_id": row["id"],
        "milestone_number": row["milestone_number"],
        "issue_numbers": numbers,
    }
    return inputs, details


async def take_over(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    user: User,
    planning_session_id: UUID,
) -> PlanningSessionView:
    """Let another teammate drive, without changing who answered any question."""
    await _owned_planning_session(connection, repository, planning_session_id)
    if not await set_driver(connection, planning_session_id, user.id):
        raise PlanningError("planning_session_abandoned", status=409)
    logger.info(
        "Planning session %s in %s taken over by %s",
        planning_session_id,
        repository.full_name,
        user.github_login,
    )
    return await view(settings, connection, repository, planning_session_id)


async def abandon(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    user: User,
    planning_session_id: UUID,
) -> PlanningSessionView:
    """End a planning session and release the brainstorm issues it claimed."""
    await _owned_planning_session(connection, repository, planning_session_id)
    if not await abandon_planning_session(connection, planning_session_id):
        raise PlanningError("planning_session_abandoned", status=409)
    logger.info(
        "Planning session %s in %s abandoned by %s",
        planning_session_id,
        repository.full_name,
        user.github_login,
    )
    return await view(settings, connection, repository, planning_session_id)


async def retry_context(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
    number: int,
) -> tuple[PlanningInputs | None, dict[str, Any], Sequence[Mapping[str, Any]]]:
    """Check the retry is allowed and collect what the next round needs from the database.

    ``None`` inputs mean a newer round is already being written and should be returned as it is.
    """
    row = await _writable_planning_session(connection, repository, planning_session_id)
    await mark_stale_planning_rounds(settings, connection, planning_session_id)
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
        return None, {"planning_session_id": planning_session_id}, ()
    inputs, details = await _round_inputs(connection, repository, row)
    return inputs, details, await answered_questions(connection, planning_session_id)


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


async def write_next_round(
    settings: Settings,
    repository: RegisteredRepository,
    user: User,
    inputs: PlanningInputs | None,
    details: dict[str, Any],
    provider: LLMProvider | None,
    history: Sequence[Mapping[str, Any]],
) -> PlanningSessionView:
    """Write the next round of an interview, or return the running one a second submit started."""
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
        history,
    )


async def next_context(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
) -> tuple[PlanningInputs | None, dict[str, Any], Sequence[Mapping[str, Any]]]:
    """Check a finished answered round and collect what the next one needs to be written.

    ``None`` inputs mean another submit already started the next round and should be returned.
    """
    row = await _writable_planning_session(connection, repository, planning_session_id)
    if row["status"] != INTERVIEWING_PLANNING_SESSION_STATUS:
        raise PlanningError("interview_finished", status=409)
    await mark_stale_planning_rounds(settings, connection, planning_session_id)
    latest = await latest_round(connection, planning_session_id)
    if latest is None:
        raise PlanningError("round_not_found", status=404)
    if latest["status"] == "running":
        return None, {"planning_session_id": planning_session_id}, ()
    if latest["status"] != "completed":
        raise PlanningError("round_not_answered", status=409)
    if len(await round_answers(connection, latest["id"])) != len(
        await round_questions(connection, latest["id"])
    ):
        raise PlanningError("round_not_answered", status=409)
    inputs, details = await _round_inputs(connection, repository, row)
    return inputs, details, await answered_questions(connection, planning_session_id)
