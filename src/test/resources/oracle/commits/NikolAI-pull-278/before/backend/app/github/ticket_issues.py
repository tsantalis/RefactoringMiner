"""The GitHub writes that turn a planning session's tickets into issues (#250, ADR 0004).

Each story becomes ``US-<n>: <name>`` in the course's user story template, a sub-issue of the
spec; each task becomes ``<n>.<i> <title>``, a sub-issue of its story; blocking links use
GitHub's issue dependencies. The credit and the GenAI disclosure are added here, so no edit can
drop them. Sub-issue and dependency links name the other issue by its id, not its number. A link
GitHub made, whose answer was lost before it was recorded, counts as made when added again.
"""

# AI contribution: 50%

import re
from collections.abc import Awaitable, Callable, Sequence
from typing import Any, Final, NamedTuple

from githubkit import GitHub, Response
from githubkit.auth import AppInstallationAuthStrategy
from githubkit.exception import RequestFailed
from pydantic import BaseModel, TypeAdapter

from app.agents.planning_tickets import ProposedStory, ProposedTask
from app.github.planning_writes import IssueAnswer, disclosure_text
from app.github.user_stories import USER_STORY_LABEL

# How GitHub's issue form shows a section left empty.
_EMPTY_SECTION: Final = "_No response_"
_US_TITLE: Final = re.compile(r"US-(\d+)\b", re.IGNORECASE)
_PAGE_SIZE: Final = 100


class TicketIssue(NamedTuple):
    """An issue GitHub created: its number, the id links name it by, and its page."""

    number: int
    id: int
    url: str


class IssueRefusedError(Exception):
    """GitHub won't create the issue as asked (422), such as on a deleted milestone or an
    assignee it can't assign: retrying the same request won't help."""


class Credit(NamedTuple):
    """Who the issues credit: the student who drove the planning session, and the one who
    reviewed the tickets and created them, named in the GenAI disclosure."""

    driver_login: str
    creator_login: str


class _Listed(BaseModel):
    title: str
    pull_request: object | None = None


class _Linked(BaseModel):
    id: int


_LISTED: Final = TypeAdapter(list[_Listed])
_LINKED: Final = TypeAdapter(list[_Linked])
# GitHub's answer when it won't create an issue as asked, or can't add a sub-issue or
# dependency link, including one that already exists.
_UNPROCESSABLE: Final = 422


def story_title(us_number: int, story: ProposedStory) -> str:
    """The course's title for a story: ``US-<n>: <short name>``."""
    return f"US-{us_number}: {story.name}"


def task_title(us_number: int, index: int, task: ProposedTask) -> str:
    """A task's title, numbered under its story as the course's tasks are: ``<n>.<i> ...``."""
    return f"{us_number}.{index} {task.title}"


def _hours(task: ProposedTask) -> str:
    return f"{task.ideal_hours:g}h"


def _section(title: str, text: str) -> str:
    return f"### {title}\n\n{text}\n\n"


def _credit(credit: Credit) -> str:
    """The GenAI disclosure as the user story form's own section, opening with who planned it,
    so a reader going section by section never takes it for part of another section."""
    planned = f"Planned by {credit.driver_login} in a NikolAI planning session.\n\n"
    return _section("GenAI disclosure", planned + disclosure_text(credit.creator_login))


def story_body(
    story: ProposedStory,
    us_number: int,
    spec_number: int,
    credit: Credit,
) -> str:
    """A story's body in the course's user story template sections, empty ones marked so."""
    criteria = "\n".join(f"- [ ] {line}" for line in story.acceptance_criteria)
    tasks = "\n".join(
        f"- [ ] {task_title(us_number, index, task)} ({_hours(task)})"
        for index, task in enumerate(story.tasks, start=1)
    )
    return (
        _section("User story", story.story)
        + _section("Acceptance criteria", criteria)
        + _section("Tasks (with ideal time)", tasks)
        + "".join(
            _section(name, _EMPTY_SECTION)
            for name in ("Story points", "Priority", "Risk", "Unit tests")
        )
        + _section("Links", f"Spec: #{spec_number}")
        + _section("Customer sign-off", "- [ ] Accepted by the stakeholder")
        + _credit(credit)
    )


def task_body(task: ProposedTask, story_number: int, credit: Credit) -> str:
    """A task's body: the story it belongs to, its ideal time, the credit and the disclosure."""
    return f"Part of #{story_number}.\n\nIdeal time: {_hours(task)}\n\n{_credit(credit)}"


def story_labels(feature_label: str) -> list[str]:
    """A story's labels: the course's user story label and the feature the student chose."""
    return [USER_STORY_LABEL, feature_label]


async def highest_story_number(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str
) -> int:
    """The highest ``US-<n>`` among the repository's issues, open or closed; 0 when none.

    Every issue counts, whatever its labels, so a story missing its label still holds its
    number. Pull requests are listed as issues too and don't count.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
        pydantic.ValidationError: GitHub's answer lacks an issue's title.
    """
    highest, page = 0, 1
    while True:
        response = await github.rest.issues.async_list_for_repo(
            owner=owner, repo=repo, state="all", per_page=_PAGE_SIZE, page=page
        )
        issues = _LISTED.validate_python(response.json())
        for issue in issues:
            found = _US_TITLE.match(issue.title)
            if found is not None and issue.pull_request is None:
                highest = max(highest, int(found.group(1)))
        if len(issues) < _PAGE_SIZE:
            return highest
        page += 1


async def create_ticket_issue(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    *,
    title: str,
    body: str,
    labels: Sequence[str],
    milestone_number: int,
    assignees: Sequence[str],
) -> TicketIssue:
    """Create one story or task issue with its labels, milestone and assignees.

    Raises:
        IssueRefusedError: GitHub won't create it as asked.
        githubkit.exception.GitHubException: GitHub refused otherwise or didn't answer.
        pydantic.ValidationError: GitHub's answer lacks the issue's number, id or page.
    """
    try:
        response = await github.rest.issues.async_create(
            owner=owner,
            repo=repo,
            data={
                "title": title,
                "body": body,
                "labels": list(labels),
                "milestone": milestone_number,
                "assignees": list(assignees),
            },
        )
    except RequestFailed as error:
        if error.response.status_code == _UNPROCESSABLE:
            raise IssueRefusedError(title) from None
        raise
    created = IssueAnswer.model_validate(response.json())
    return TicketIssue(created.number, created.id, created.html_url)


async def _listed(list_page: Callable[[int], Awaitable[Response[Any, Any]]], issue_id: int) -> bool:
    """Whether the issue ``issue_id`` is in a paged list of linked issues."""
    page = 1
    while True:
        linked = _LINKED.validate_python((await list_page(page)).json())
        if any(issue.id == issue_id for issue in linked):
            return True
        if len(linked) < _PAGE_SIZE:
            return False
        page += 1


async def _add_link(
    add: Callable[[], Awaitable[object]],
    list_page: Callable[[int], Awaitable[Response[Any, Any]]],
    issue_id: int,
) -> None:
    """Add a link, unless GitHub refuses it because it is already there."""
    try:
        await add()
    except RequestFailed as error:
        if error.response.status_code != _UNPROCESSABLE or not await _listed(list_page, issue_id):
            raise


async def add_sub_issue(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    parent_number: int,
    child_id: int,
) -> None:
    """Put the issue ``child_id`` under ``parent_number``, or leave it there if it already is.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
        pydantic.ValidationError: GitHub's list of sub-issues lacks their ids.
    """
    issues = github.rest.issues
    await _add_link(
        lambda: issues.async_add_sub_issue(
            owner=owner, repo=repo, issue_number=parent_number, data={"sub_issue_id": child_id}
        ),
        lambda page: issues.async_list_sub_issues(
            owner=owner, repo=repo, issue_number=parent_number, per_page=_PAGE_SIZE, page=page
        ),
        child_id,
    )


async def add_blocked_by(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    blocked_number: int,
    blocker_id: int,
) -> None:
    """Mark ``blocked_number`` as blocked by the issue ``blocker_id``, unless it already is.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
        pydantic.ValidationError: GitHub's list of blocking issues lacks their ids.
    """
    issues = github.rest.issues
    await _add_link(
        lambda: issues.async_add_blocked_by_dependency(
            owner=owner, repo=repo, issue_number=blocked_number, data={"issue_id": blocker_id}
        ),
        lambda page: issues.async_list_dependencies_blocked_by(
            owner=owner, repo=repo, issue_number=blocked_number, per_page=_PAGE_SIZE, page=page
        ),
        blocker_id,
    )
