"""The rules and steps a planning round shares between starting and retrying it (#246).

A round is stored before the model runs: a failure then leaves a reason the dashboard can show
and a round it can retry, without any GitHub write. Services raise :class:`PlanningError`; the
route turns it into an HTTP answer. Database steps are short, because a model call can take much
longer than a request connection's deadline.
"""

# AI contribution: 50%

import logging
from collections.abc import Awaitable, Callable, Mapping, Sequence
from dataclasses import dataclass, field, replace
from datetime import UTC, datetime, timedelta
from typing import Any
from uuid import UUID

from githubkit.exception import GitHubException
from psycopg import AsyncConnection
from psycopg.rows import DictRow
from pydantic import BaseModel, ValidationError

from app.agents.base import AgentContext
from app.agents.planning_session import (
    CouldNotPlan,
    PlanningQuestion,
    PlanningSessionAgent,
    other_index,
    parse_questions,
)
from app.core.config import ConfigurationError, Settings
from app.db.models.planning_sessions import (
    PlanningAnswerView,
    PlanningDriver,
    PlanningIssue,
    PlanningMilestone,
    PlanningQuestionView,
    PlanningRoundView,
    PlanningSessionView,
)
from app.db.repositories.courses import team_course_requirements, team_project_requirements
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.planning_sessions import (
    all_rounds,
    find_planning_session,
    mark_stale_rounds,
    planning_session_issues,
    round_answers,
    round_questions,
    save_failure,
    save_questions,
)
from app.db.steps import database_url, in_database
from app.github.brainstorm_issues import is_brainstorm_label
from app.github.client import repository_client
from app.github.payloads import Issue
from app.github.planning_inputs import ClosedMilestoneError, Milestone, read_milestone
from app.github.user_stories import (
    TooManyUserStoriesError,
    UserStory,
    list_user_stories,
    read_issue,
)
from app.providers.base import LLMProvider
from app.providers.errors import LLMError, LLMResponseError
from app.services.model_slots import model_call_slots
from app.services.planning_prompt import build_prompt

logger = logging.getLogger(__name__)

FAILURE_REASONS: dict[CouldNotPlan, str] = {
    CouldNotPlan.NOT_CONFIGURED: "No AI model is configured on this NikolAI server.",
    CouldNotPlan.MODEL_UNAVAILABLE: "The AI model couldn't be reached. Try again later.",
    CouldNotPlan.INVALID_REPLY: "The AI model's answer couldn't be used. Try again.",
    CouldNotPlan.TOO_MANY_STORIES: (
        "This repository has too many user stories for the interview to read."
    ),
    CouldNotPlan.GITHUB_UNAVAILABLE: "GitHub couldn't be read. Try again later.",
    CouldNotPlan.MILESTONE_CLOSED: "The milestone is no longer open on GitHub.",
}
MAX_PLANNED_ISSUES: int = 20
FREE_TEXT_LIMIT: int = 2_000

_DatabaseStep = Callable[[AsyncConnection[DictRow]], Awaitable[bool | None]]


class CannotAskError(Exception):
    """No usable round could be written; the code is stored on the round."""

    def __init__(self, code: CouldNotPlan) -> None:
        super().__init__(code.value)
        self.code = code


class PlanningError(Exception):
    """A planning request the service refuses; `code` is the API's `detail.code`."""

    def __init__(self, code: str, *, status: int = 400, **extra: str) -> None:
        super().__init__(code)
        self.code = code
        self.status_code = status
        self.extra = extra


class AnswerInput(BaseModel):
    """One student's choice, or their own text when they picked "Other"."""

    question_id: UUID
    choice: int | None = None
    free_text: str | None = None


@dataclass
class PlanningInputs:
    """The untrusted text and GitHub issues a model call is grounded in."""

    project: str
    course: str
    issues: list[Issue] = field(default_factory=list)
    stories: list[UserStory] = field(default_factory=list)


async def prepare(
    connection: AsyncConnection[DictRow], repository: RegisteredRepository
) -> PlanningInputs:
    """Read the requirements a planning session's questions are checked against."""
    project = await team_project_requirements(connection, repository.team_id)
    course = await team_course_requirements(connection, repository.team_id)
    return PlanningInputs(project=project, course=course)


async def read_inputs(
    settings: Settings,
    repository: RegisteredRepository,
    inputs: PlanningInputs,
    milestone_number: int,
    numbers: Sequence[int],
) -> tuple[Milestone, PlanningInputs, CouldNotPlan | None]:
    """Read the milestone, brainstorm issues and user stories GitHub has now."""
    owner, repo_name = repository.full_name.split("/", 1)
    try:
        github = await repository_client(settings, owner, repo_name)
        async with github:
            milestone = await read_milestone(github, owner, repo_name, milestone_number)
            issues = [await read_issue(github, owner, repo_name, number) for number in numbers]
            try:
                stories = await list_user_stories(github, owner, repo_name)
                failure = None
            except TooManyUserStoriesError:
                stories, failure = [], CouldNotPlan.TOO_MANY_STORIES
    except ClosedMilestoneError as error:
        raise PlanningError(CouldNotPlan.MILESTONE_CLOSED.value, status=409) from error
    except (GitHubException, ConfigurationError, ValidationError) as error:
        logger.error(
            "Could not read planning inputs of %s: %s", repository.full_name, type(error).__name__
        )
        raise PlanningError("github_unavailable", status=503) from None
    return milestone, replace(inputs, issues=issues, stories=stories), failure


def valid_issues(issues: Sequence[Issue]) -> list[Issue]:
    """Only open brainstorm issues can be planned, and there must be at least one."""
    if not issues:
        raise PlanningError("no_brainstorm_issues")
    for issue in issues:
        if issue.state != "open" or not any(
            is_brainstorm_label(label.name) for label in issue.labels
        ):
            raise PlanningError("not_a_brainstorm_issue", issue_number=str(issue.number))
    return list(issues)


async def ask(
    provider: LLMProvider | None,
    repository: RegisteredRepository,
    planning_session_id: UUID,
    inputs: PlanningInputs,
    history: Sequence[Mapping[str, Any]] = (),
) -> list[PlanningQuestion]:
    """The validated questions, or why they could not be written."""
    if provider is None:
        raise CannotAskError(CouldNotPlan.NOT_CONFIGURED)
    context = AgentContext(
        prompt=build_prompt(inputs.project, inputs.course, inputs.issues, inputs.stories, history)
    )
    try:
        async with model_call_slots():
            result = await PlanningSessionAgent(provider).run(context)
    except LLMError as error:
        logger.warning(
            "Planning round failed for %s (planning session %s): %s",
            repository.full_name,
            planning_session_id,
            type(error).__name__,
        )
        raise CannotAskError(CouldNotPlan.MODEL_UNAVAILABLE) from error
    try:
        questions = parse_questions(result.content)
    except LLMResponseError as error:
        logger.warning(
            "Planning reply was unusable for %s (planning session %s): %s",
            repository.full_name,
            planning_session_id,
            type(error).__name__,
        )
        raise CannotAskError(CouldNotPlan.INVALID_REPLY) from error
    if not questions and not history:
        logger.warning(
            "Planning reply had no first-round questions for %s (planning session %s)",
            repository.full_name,
            planning_session_id,
        )
        raise CannotAskError(CouldNotPlan.INVALID_REPLY)
    return questions


async def mark_stale_planning_rounds(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    planning_session_id: UUID,
) -> None:
    """A round still running past the model budget was interrupted."""
    await mark_stale_rounds(
        connection,
        datetime.now(UTC) - timedelta(seconds=settings.planning_round_stale_seconds),
        planning_session_id,
    )


async def view(
    settings: Settings,
    connection: AsyncConnection[DictRow],
    repository: RegisteredRepository,
    planning_session_id: UUID,
) -> PlanningSessionView:
    """The planning session as the dashboard sees it, including its newest round."""
    row = await find_planning_session(connection, planning_session_id)
    if row is None or row["repository_id"] != repository.id:
        raise PlanningError("planning_session_not_found", status=404)
    await mark_stale_planning_rounds(settings, connection, planning_session_id)
    issues = [
        PlanningIssue(
            number=item["number"],
            title=item["title"],
            url=f"https://github.com/{repository.full_name}/issues/{item['number']}",
            planning_session_id=item["claimant"],
        )
        for item in await planning_session_issues(connection, planning_session_id)
    ]
    rounds = await all_rounds(connection, planning_session_id)
    if not rounds:
        raise RuntimeError("A planning session has no round")
    current = rounds[-1]
    return PlanningSessionView(
        planning_session_id=planning_session_id,
        status=row["status"],
        driver=PlanningDriver(id=row["driver_user_id"], login=row["driver_login"]),
        milestone=PlanningMilestone(
            number=row["milestone_number"],
            title=row["milestone_title"],
            due_on=row["milestone_due_on"],
        ),
        issues=issues,
        round=await _round_view(connection, current),
        rounds=[await _round_view(connection, item) for item in rounds],
    )


async def _round_view(
    connection: AsyncConnection[DictRow], row: Mapping[str, Any]
) -> PlanningRoundView:
    questions = [
        PlanningQuestionView(
            id=item["id"],
            text=item["text"],
            options=item["options"],
            recommended=item["recommended"],
            other_index=other_index(item["options"]),
        )
        for item in await round_questions(connection, row["id"])
    ]
    answers = [PlanningAnswerView(**item) for item in await round_answers(connection, row["id"])]
    return PlanningRoundView(
        number=row["number"],
        status=row["status"],
        failure_code=row["failure_code"],
        failure_reason=row["failure_reason"],
        questions=questions,
        answers=answers,
    )


async def read_view(
    settings: Settings, repository: RegisteredRepository, planning_session_id: UUID
) -> PlanningSessionView:
    """Read the planning session in its own short database block, after a model or GitHub call."""

    async def work(connection: AsyncConnection[DictRow]) -> PlanningSessionView:
        return await view(settings, connection, repository, planning_session_id)

    return await in_database(database_url(settings), work)


async def _save(
    settings: Settings,
    repository: RegisteredRepository,
    planning_session_id: UUID,
    step: _DatabaseStep,
) -> tuple[bool | None, PlanningSessionView]:
    """Write one round result, then read back what a teammate will see."""

    async def work(connection: AsyncConnection[DictRow]) -> tuple[bool | None, PlanningSessionView]:
        stored = await step(connection)
        return stored, await view(settings, connection, repository, planning_session_id)

    return await in_database(database_url(settings), work)


async def write_round(
    settings: Settings,
    repository: RegisteredRepository,
    planning_session_id: UUID,
    round_row: Mapping[str, Any],
    provider: LLMProvider | None,
    inputs: PlanningInputs,
    failure: CouldNotPlan | None,
    history: Sequence[Mapping[str, Any]] = (),
) -> PlanningSessionView:
    """Store either the validated questions or the reason they could not be written."""
    if failure is None:
        try:
            questions = await ask(provider, repository, planning_session_id, inputs, history)
        except CannotAskError as error:
            failure = error.code
        else:
            stored, result = await _save(
                settings,
                repository,
                planning_session_id,
                lambda connection: save_questions(
                    connection,
                    round_row["id"],
                    questions,
                    planning_session_id=planning_session_id,
                    finish=not questions,
                ),
            )
            if not stored:
                logger.info(
                    "Dropped a planning round for %s: planning session %s was abandoned",
                    repository.full_name,
                    planning_session_id,
                )
                raise PlanningError("planning_session_abandoned", status=409)
            return result
    if failure is None:  # CannotAskError above always supplies one.
        raise RuntimeError("A failed round has no failure code")
    _, result = await _save(
        settings,
        repository,
        planning_session_id,
        lambda connection: save_failure(
            connection, round_row["id"], failure.value, FAILURE_REASONS[failure]
        ),
    )
    return result


def validated_answers(
    answers: Sequence[AnswerInput], questions: Sequence[Mapping[str, Any]]
) -> list[AnswerInput]:
    """Every answer must name one real question and give exactly one in-range choice."""
    if not answers:
        raise PlanningError("no_answers")
    usable = {item["id"]: other_index(item["options"]) for item in questions}
    seen: set[UUID] = set()
    checked = []
    for answer in answers:
        choice_limit = usable.get(answer.question_id)
        if choice_limit is None or answer.question_id in seen:
            raise PlanningError("invalid_answer")
        seen.add(answer.question_id)
        if (answer.choice is None) == (answer.free_text is None):
            raise PlanningError("invalid_answer")
        if answer.choice is not None and not 1 <= answer.choice < choice_limit:
            raise PlanningError("invalid_answer")
        if (
            answer.free_text is not None
            and not 0 < len(answer.free_text.strip()) <= FREE_TEXT_LIMIT
        ):
            raise PlanningError("invalid_answer")
        checked.append(answer)
    return checked
