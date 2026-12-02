"""The GitHub inputs a planning session starts from (US-21, #246).

Milestones and issues are read from GitHub at start time, not stored: the student picks from
the repository's current ones. Pydantic reads only the fields NikolAI uses, so GitHub adding a
field doesn't break planning (the same approach as ``app.github.user_stories``).
"""

# AI contribution: 50%

from datetime import datetime
from typing import Final, Literal, NamedTuple

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from pydantic import BaseModel, TypeAdapter

MAX_MILESTONES: Final = 100


class Milestone(NamedTuple):
    """The GitHub milestone fields a planning session records."""

    number: int
    title: str
    due_on: datetime | None


class _Milestone(BaseModel):
    number: int
    title: str
    state: Literal["open", "closed"]
    due_on: datetime | None = None


_LISTED_MILESTONES: Final = TypeAdapter(list[_Milestone])


class ClosedMilestoneError(Exception):
    """The chosen milestone has been closed on GitHub since the dashboard listed it."""


def _milestone(payload: object) -> Milestone:
    item = _Milestone.model_validate(payload)
    return Milestone(item.number, item.title, item.due_on)


async def read_milestone(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str, number: int
) -> Milestone:
    """The chosen milestone, if it is still open on GitHub."""
    response = await github.rest.issues.async_get_milestone(owner, repo, number)
    item = _Milestone.model_validate(response.json())
    if item.state != "open":
        raise ClosedMilestoneError
    return Milestone(item.number, item.title, item.due_on)


async def list_open_milestones(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str
) -> list[Milestone]:
    """The repository's open milestones, as GitHub lists them."""
    response = await github.rest.issues.async_list_milestones(
        owner, repo, state="open", per_page=MAX_MILESTONES
    )
    return [_milestone(item) for item in _LISTED_MILESTONES.validate_python(response.json())]
