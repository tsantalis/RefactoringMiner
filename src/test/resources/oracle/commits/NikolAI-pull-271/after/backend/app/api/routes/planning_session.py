"""Planning sessions: start, read, answer, take over, abandon and retry (US-21, #246/#247).

Like the other repository routes, a request needs a session (401) and an allowed ``Origin`` for
writes (403). This route opens the request connection, runs the access check and turns a service's
:class:`PlanningError` into a clean HTTP answer. Staff and granted stakeholders read planning
sessions but cannot change one. Model and GitHub calls run outside the short connection block;
the services use their own database steps for the writes that follow.
"""

# AI contribution: 50%

from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Path, status
from psycopg import AsyncConnection
from psycopg.rows import DictRow
from pydantic import BaseModel, Field, field_validator

from app.api.dependencies import (
    current_user,
    database,
    get_llm_provider,
    require_allowed_origin,
)
from app.api.repository_access import (
    Owner,
    Repo,
    may_read_team,
    readable_repository,
)
from app.core.config import Settings, get_settings
from app.db.models.planning_sessions import PlanningSessionOptions, PlanningSessionView
from app.db.models.users import User
from app.db.repositories.feedback import RegisteredRepository
from app.providers.base import LLMProvider
from app.services.access import can_plan_for_team
from app.services.planning_options import options_scope, planning_session_options
from app.services.planning_rounds import (
    MAX_PLANNED_ISSUES,
    AnswerInput,
    PlanningError,
    prepare,
    view,
)
from app.services.planning_session import (
    abandon,
    answer,
    next_context,
    retry_context,
    take_over,
    write_next_round,
)
from app.services.planning_start import start

router = APIRouter(tags=["planning session"])

SignedIn = Annotated[User, Depends(current_user)]
AppSettings = Annotated[Settings, Depends(get_settings)]
Provider = Annotated[LLMProvider | None, Depends(get_llm_provider)]
RoundNumber = Annotated[int, Path(ge=1)]


class StartPlanningSessionRequest(BaseModel):
    """The GitHub milestone and brainstorm issues a planning session covers."""

    milestone_number: int = Field(ge=1, description="GitHub's number, not its id")
    brainstorm_issue_numbers: list[Annotated[int, Field(ge=1)]] = Field(
        min_length=1, max_length=MAX_PLANNED_ISSUES
    )

    @field_validator("brainstorm_issue_numbers")
    @classmethod
    def _each_issue_once(cls, numbers: list[int]) -> list[int]:
        """An issue claimed twice would violate the claim constraint and fail the request."""
        if len(set(numbers)) != len(numbers):
            raise ValueError("List each brainstorm issue only once")
        return numbers


class AnswerRoundRequest(BaseModel):
    """One answer per question the student chose to answer in this round."""

    answers: list[AnswerInput] = Field(min_length=1)


def _http(error: PlanningError) -> HTTPException:
    """The service's refusal as the API's ``detail.code`` and status."""
    return HTTPException(error.status_code, detail={"code": error.code, **error.extra})


async def _repository(
    connection: AsyncConnection[DictRow],
    owner: str,
    repo: str,
    user: User,
    *,
    may_plan: bool,
) -> RegisteredRepository:
    """The repository the request names, writable only by the team's students."""
    repository = await readable_repository(connection, owner, repo, user)
    if may_plan and not await can_plan_for_team(connection, user.id, repository.team_id):
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Only the team's students can plan")
    return repository


@router.get(
    "/api/teams/{team_id}/planning/sessions/options",
    response_model=PlanningSessionOptions,
)
async def get_planning_session_options(
    team_id: UUID, user: SignedIn, settings: AppSettings
) -> PlanningSessionOptions:
    """The team's repositories' open milestones and unclaimed brainstorm issues."""
    async with database(settings) as connection:
        if not await may_read_team(connection, user, team_id, "planning session options"):
            raise HTTPException(status.HTTP_403_FORBIDDEN, "You don't have access to this team")
        scope = await options_scope(connection, team_id)
    return await planning_session_options(settings, team_id, scope)


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def start_planning_session(
    owner: Owner,
    repo: Repo,
    request: StartPlanningSessionRequest,
    user: SignedIn,
    settings: AppSettings,
    provider: Provider,
) -> PlanningSessionView:
    """Start (or resume) a planning session and write its first round of questions."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            inputs = await prepare(connection, repository)
        return await start(
            settings,
            repository,
            user,
            inputs,
            request.milestone_number,
            request.brainstorm_issue_numbers,
            provider,
        )
    except PlanningError as error:
        raise _http(error) from error


@router.get(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}",
    response_model=PlanningSessionView,
)
async def get_planning_session(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    user: SignedIn,
    settings: AppSettings,
) -> PlanningSessionView:
    """A planning session and its newest round, for anyone who may read the team."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=False)
            return await view(settings, connection, repository, planning_session_id)
    except PlanningError as error:
        raise _http(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}/takeover",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def take_over_planning_session(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    user: SignedIn,
    settings: AppSettings,
) -> PlanningSessionView:
    """Hand the planning session to another student on the team."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            return await take_over(settings, connection, repository, user, planning_session_id)
    except PlanningError as error:
        raise _http(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}/abandon",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def abandon_planning_session(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    user: SignedIn,
    settings: AppSettings,
) -> PlanningSessionView:
    """Abandon a planning session, releasing its brainstorm issue claims."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            return await abandon(settings, connection, repository, user, planning_session_id)
    except PlanningError as error:
        raise _http(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}/rounds/{number}/answers",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def answer_planning_round(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    number: RoundNumber,
    request: AnswerRoundRequest,
    user: SignedIn,
    settings: AppSettings,
) -> PlanningSessionView:
    """Save an option or free-text answer to each question of a completed round."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            return await answer(
                settings,
                connection,
                repository,
                user,
                planning_session_id,
                number,
                request.answers,
            )
    except PlanningError as error:
        raise _http(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}/rounds/next",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def next_planning_round(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    user: SignedIn,
    settings: AppSettings,
    provider: Provider,
) -> PlanningSessionView:
    """Ask the next round, building on every question and answer written so far."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            inputs, details, history = await next_context(
                settings, connection, repository, planning_session_id
            )
        return await write_next_round(
            settings, repository, user, inputs, details, provider, history
        )
    except PlanningError as error:
        raise _http(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/sessions/{planning_session_id}/rounds/{number}/retry",
    dependencies=[Depends(require_allowed_origin)],
    response_model=PlanningSessionView,
)
async def retry_planning_round(
    owner: Owner,
    repo: Repo,
    planning_session_id: UUID,
    number: RoundNumber,
    user: SignedIn,
    settings: AppSettings,
    provider: Provider,
) -> PlanningSessionView:
    """Write a failed or interrupted round again; a second submit sees the running one."""
    try:
        async with database(settings) as connection:
            repository = await _repository(connection, owner, repo, user, may_plan=True)
            inputs, details, history = await retry_context(
                settings, connection, repository, planning_session_id, number
            )
        return await write_next_round(
            settings, repository, user, inputs, details, provider, history
        )
    except PlanningError as error:
        raise _http(error) from error
