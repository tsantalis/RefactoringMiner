"""Every GitHub write a planning session makes, through the App's installation (ADR 0004).

This is the only planning session code that writes to GitHub (#248): it creates the spec's epic
issue and closes the planned brainstorm issues with a link to it. The credit line and the GenAI
disclosure are added here, after the student's edit, so no edit can drop them. "Fill in" (#252)
writes a story's confirmed estimates into its issue text here too. Pydantic reads
only the fields NikolAI uses from GitHub's answers, as ``app.github.planning_inputs`` does.
"""

# AI contribution: 50%

from collections.abc import Sequence
from typing import Final, NamedTuple

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from pydantic import BaseModel

# How the course marks a spec's epic, so it is told apart from the brainstorm epic.
SPEC_TITLE_PREFIX: Final = "Spec: "


class CreatedIssue(NamedTuple):
    """The epic GitHub created: its number and the page a student opens."""

    number: int
    url: str


class IssueAnswer(BaseModel):
    """What planning reads from GitHub's answer to creating an issue."""

    number: int
    id: int
    html_url: str


def disclosure_text(login: str) -> str:
    """What every planning issue discloses, naming the student who reviewed and published it,
    who may not be the one driving the planning session."""
    return (
        "Drafted with the assistance of NikolAI (an AI planning agent).\n"
        f"{login} reviewed it before publishing."
    )


def genai_disclosure(login: str) -> str:
    """The GenAI disclosure section that ends a spec's body."""
    return f"## GenAI disclosure\n\n{disclosure_text(login)}"


def spec_issue_body(
    body: str, driver_login: str, publisher_login: str, brainstorm_numbers: Sequence[int]
) -> str:
    """The epic's body: the edited spec, the driver's credit and the publisher's disclosure."""
    planned = ", ".join(f"#{number}" for number in brainstorm_numbers) or "none"
    return (
        f"{body.strip()}\n\n---\n\n"
        f"Planned by {driver_login} in a NikolAI planning session. "
        f"Brainstorm issues: {planned}.\n\n"
        f"{genai_disclosure(publisher_login)}\n"
    )


def brainstorm_closing_comment(spec: CreatedIssue) -> str:
    """The comment that tells a brainstorm issue's readers where its plan went."""
    return f"Planned in the spec #{spec.number}: {spec.url}"


def spec_issue_title(title: str) -> str:
    """The epic's title on one line, marked as a spec as the course's epics are."""
    one_line = " ".join(title.split())
    if one_line.casefold().startswith(SPEC_TITLE_PREFIX.casefold()):
        return one_line
    return SPEC_TITLE_PREFIX + one_line


async def create_spec_epic(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    *,
    title: str,
    body: str,
    milestone_number: int,
) -> CreatedIssue:
    """Create the spec's epic issue on the planning session's milestone.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
        pydantic.ValidationError: GitHub's answer lacks the issue's number, id or page.
    """
    response = await github.rest.issues.async_create(
        owner=owner,
        repo=repo,
        data={"title": title, "body": body, "milestone": milestone_number},
    )
    created = IssueAnswer.model_validate(response.json())
    return CreatedIssue(created.number, created.html_url)


async def comment_on_brainstorm_issue(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    number: int,
    spec: CreatedIssue,
) -> None:
    """Comment with the spec's link on a brainstorm issue, before it is closed.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
    """
    await github.rest.issues.async_create_comment(
        owner=owner,
        repo=repo,
        issue_number=number,
        data={"body": brainstorm_closing_comment(spec)},
    )


async def close_brainstorm_issue(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str, number: int
) -> None:
    """Close a planned brainstorm issue as completed.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
    """
    await github.rest.issues.async_update(
        owner=owner,
        repo=repo,
        issue_number=number,
        data={"state": "closed", "state_reason": "completed"},
    )


async def update_issue_body(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str, number: int, body: str
) -> None:
    """Replace an issue's text, as "Fill in" does once a student confirms the values.

    Raises:
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
    """
    await github.rest.issues.async_update(
        owner=owner, repo=repo, issue_number=number, data={"body": body}
    )
