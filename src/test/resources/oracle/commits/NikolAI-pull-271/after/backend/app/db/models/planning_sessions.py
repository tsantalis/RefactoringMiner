"""The planning session as the API returns it (US-21, #246).

Terms follow ``GLOSSARY.md`` (Planning). A "session" alone still means a signed-in browser;
every name here says "planning session". The round is what the dashboard polls while the model
writes it, and what it shows once the questions (and later the answers) are stored.
"""

# AI contribution: 50%

from datetime import datetime
from typing import Final, Literal
from uuid import UUID

from pydantic import BaseModel, Field

PlanningSessionStatus = Literal[
    "interviewing",
    "writing_spec",
    "spec_draft",
    "spec_published",
    "tickets_draft",
    "tickets_created",
    "abandoned",
]
RoundStatus = Literal["running", "completed", "failed", "interrupted"]

# The one runtime value behind "an abandoned planning session is finished".
ABANDONED_PLANNING_SESSION_STATUS: Final = "abandoned"
# The one runtime value behind "this planning session is still interviewing".
INTERVIEWING_PLANNING_SESSION_STATUS: Final = "interviewing"


class PlanningMilestone(BaseModel):
    """The GitHub milestone a planning session plans from."""

    number: int
    title: str
    due_on: datetime | None = None


class PlanningDriver(BaseModel):
    """The student currently driving the planning session."""

    id: UUID
    login: str


class PlanningIssue(BaseModel):
    """A brainstorm issue, and the planning session that has claimed it, if any."""

    number: int
    title: str
    url: str
    planning_session_id: UUID | None = None


class PlanningQuestionView(BaseModel):
    """One stored question, including the "Other" choice after the options."""

    id: UUID
    text: str
    options: list[str] = Field(min_length=2, max_length=4)
    recommended: int = Field(ge=1)
    other_index: int = Field(ge=3)


class PlanningAnswerView(BaseModel):
    """A student's answer to one question: an option or their own text, never both."""

    question_id: UUID
    answered_by: str
    choice: int | None = None
    free_text: str | None = None


class PlanningRoundView(BaseModel):
    """One round of questions, with its stored failure reason when it could not be written."""

    number: int
    status: RoundStatus
    failure_code: str | None = None
    failure_reason: str | None = None
    questions: list[PlanningQuestionView] = []
    answers: list[PlanningAnswerView] = []


class PlanningSessionView(BaseModel):
    """A planning session, its newest round and every earlier round, as one API response."""

    planning_session_id: UUID
    status: PlanningSessionStatus
    driver: PlanningDriver
    milestone: PlanningMilestone
    issues: list[PlanningIssue]
    round: PlanningRoundView
    rounds: list[PlanningRoundView]


class PlanningSessionSummary(BaseModel):
    """One team's planning session in the list, with the state a teammate can act on."""

    planning_session_id: UUID
    repository: str
    status: PlanningSessionStatus
    driver: PlanningDriver
    milestone: PlanningMilestone
    updated_at: datetime


class PlanningSessionRepositoryOptions(BaseModel):
    """One repository's milestones and brainstorm issues, for starting a planning session.

    ``more`` and ``all_url`` say where to find the brainstorm issues past the first page,
    the same way the Brainstorm list does.
    """

    full_name: str
    status: Literal["listed", "failed"]
    milestones: list[PlanningMilestone] = []
    brainstorm_issues: list[PlanningIssue] = []
    more: bool = False
    all_url: str = ""


class PlanningSessionOptions(BaseModel):
    """What the dashboard needs to start or continue a planning session for a team."""

    repositories: list[PlanningSessionRepositoryOptions]
    has_project_requirements: bool
    planning_sessions: list[PlanningSessionSummary]
