"""Shared setup for the "Fill in" API tests (#252).

Pixel's repository has three user stories on milestone 3, from the same network-like fake
GitHub API the other planning tests use: #4 with some estimates filled, #5 with all of them,
and #6 with none. #7 is on milestone 4 and #8 is a brainstorm issue, so neither is listed.
"""

# AI contribution: 50%

import json
from typing import Any, Final

import pytest
from fastapi.testclient import TestClient

from tests.api.planning_session_support import MILESTONE_NUMBER, REPO, PlanningGitHubApi
from tests.fake_github_api import github_issue

STORIES_PATH: Final = f"/api/repos/{REPO}/planning/milestones/{MILESTONE_NUMBER}/stories"

PARTLY_FILLED: Final = """### User story

As a student, I want to see my team's ideas, so that we can plan them.

### Tasks (with ideal time)

- [ ] 4.1 List the ideas (3h)
- [ ] 4.2 Show who wrote each idea

### Story points

_No response_

### Priority

High

### Risk

_No response_
"""
ALL_FILLED: Final = (
    "### Tasks (with ideal time)\n\n- [ ] 5.1 Add the button (2h)\n\n"
    "### Story points\n\n3\n\n### Priority\n\nLow\n\n### Risk\n\nLow\n"
)
NOTHING_FILLED: Final = "As a TA, I want a list of the teams, so that I can grade them."

# A usable suggestion for #4: story points, risk and task 4.2 are empty there.
SUGGESTION: Final = json.dumps(
    {
        "story_points": 5,
        "priority": "Low",
        "risk": "medium",
        "tasks": [{"task": 1, "ideal_hours": 2}],
    }
)


def story_issue(number: int, title: str, body: str, milestone: int) -> dict[str, Any]:
    """A ``user story`` issue on ``milestone``, as GitHub lists it."""
    issue = github_issue(number, title, body=body)
    issue["milestone"] = {"id": 900 + milestone, "number": milestone, "title": "Iteration"}
    return issue


@pytest.fixture
def stories(github: PlanningGitHubApi) -> PlanningGitHubApi:
    assert github.issues is not None
    github.issues += [
        story_issue(4, "US-4: Ideas page", PARTLY_FILLED, MILESTONE_NUMBER),
        story_issue(5, "US-5: Export", ALL_FILLED, MILESTONE_NUMBER),
        story_issue(6, "US-6: Team list", NOTHING_FILLED, MILESTONE_NUMBER),
        story_issue(7, "US-7: Later", PARTLY_FILLED, 4),
    ]
    brainstorm = github_issue(8, "An idea", label="brainstorm", body=NOTHING_FILLED)
    brainstorm["milestone"] = {"id": 903, "number": MILESTONE_NUMBER, "title": "Iteration"}
    github.issues.append(brainstorm)
    return github


def fill_in_path(number: int) -> str:
    """Where a student asks NikolAI to suggest a story's empty estimates."""
    return f"/api/repos/{REPO}/planning/stories/{number}/fill-in"


def confirm_path(number: int) -> str:
    """Where a student confirms the suggested values they edited."""
    return f"{fill_in_path(number)}/confirm"


def listed(client: TestClient, number: int) -> dict[str, Any]:
    """Story ``number`` as the milestone's list shows it now."""
    response = client.get(STORIES_PATH)
    assert response.status_code == 200
    found: dict[str, Any] = next(
        story for story in response.json()["stories"] if story["number"] == number
    )
    return found


def body_updates(github: PlanningGitHubApi) -> list[tuple[int, str]]:
    """The issue bodies NikolAI wrote to GitHub, in order."""
    return [(number, data["body"]) for number, data in github.updated if "body" in data]
