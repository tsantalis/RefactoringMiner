"""One way for a planning step to ask its agent and store the answer (#248, #249).

Writing the spec and proposing the tickets both ask one agent once, keep the reply only when
it parses, and store either the result or why there is none. The steps differ only in the
agent, the parser and the rows they write, so those are what they pass in.
"""

# AI contribution: 50%

import logging
from collections.abc import Awaitable, Callable
from typing import Protocol
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.rows import DictRow

from app.agents.base import Agent, AgentContext
from app.agents.planning_session import CouldNotPlan
from app.core.config import Settings
from app.db.models.planning_sessions import PlanningSessionView
from app.db.repositories.feedback import RegisteredRepository
from app.db.steps import database_url, in_database
from app.providers.base import LLMProvider
from app.providers.errors import LLMError, LLMResponseError
from app.services.model_slots import model_call_slots
from app.services.planning_rounds import FAILURE_REASONS, CannotAskError, PlanningError, view

logger = logging.getLogger(__name__)


class SaveFailure(Protocol):
    """A repository function that stores why a step's model call gave nothing usable."""

    async def __call__(
        self,
        connection: AsyncConnection[DictRow],
        planning_session_id: UUID,
        code: str | None,
        reason: str | None,
    ) -> None: ...


async def ask_planning_agent[T](
    provider: LLMProvider | None,
    agent: Callable[[LLMProvider], Agent],
    prompt: str,
    parse: Callable[[str], T],
    what: str,
    target: tuple[RegisteredRepository, UUID | str],
) -> T:
    """The agent's parsed reply, or :class:`CannotAskError` saying why there is none.

    ``what`` names the step in the log ("Spec", "Tickets", "Fill-in"); ``target`` is the
    repository and the planning session (or, for "Fill in", the story) the call is for,
    logged with it.
    """
    if provider is None:
        raise CannotAskError(CouldNotPlan.NOT_CONFIGURED)
    repository, subject = target
    about = f"planning session {subject}" if isinstance(subject, UUID) else subject
    try:
        async with model_call_slots():
            result = await agent(provider).run(AgentContext(prompt=prompt))
        return parse(result.content)
    except LLMResponseError as error:
        logger.warning(
            "%s reply was unusable for %s (%s): %s",
            what,
            repository.full_name,
            about,
            type(error).__name__,
        )
        raise CannotAskError(CouldNotPlan.INVALID_REPLY) from error
    except LLMError as error:
        logger.warning(
            "%s could not be written for %s (%s): %s",
            what,
            repository.full_name,
            about,
            type(error).__name__,
        )
        raise CannotAskError(CouldNotPlan.MODEL_UNAVAILABLE) from error


async def store_failure(
    settings: Settings,
    target: tuple[RegisteredRepository, UUID],
    error: CannotAskError,
    save_failure: SaveFailure,
) -> PlanningSessionView:
    """Store why the step has no result, with the reason the dashboard shows; return the view."""
    repository, planning_session_id = target
    code = error.code

    async def fail(connection: AsyncConnection[DictRow]) -> PlanningSessionView:
        await save_failure(connection, planning_session_id, code.value, FAILURE_REASONS[code])
        return await view(settings, connection, repository, planning_session_id)

    return await in_database(database_url(settings), fail)


async def store_result(
    settings: Settings,
    target: tuple[RegisteredRepository, UUID],
    save: Callable[[AsyncConnection[DictRow]], Awaitable[bool]],
) -> PlanningSessionView:
    """Store the step's result with ``save`` and return the view.

    ``save`` returns False when the planning session moved on while the model was answering.
    """
    repository, planning_session_id = target

    async def saved(connection: AsyncConnection[DictRow]) -> PlanningSessionView:
        if not await save(connection):
            raise PlanningError("planning_session_abandoned", status=409)
        return await view(settings, connection, repository, planning_session_id)

    return await in_database(database_url(settings), saved)
