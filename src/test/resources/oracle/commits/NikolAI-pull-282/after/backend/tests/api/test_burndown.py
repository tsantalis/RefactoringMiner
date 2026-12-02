"""A milestone's burndown (#254): the daily snapshot called with fixed dates, read through the API.

Snapshots are recorded by calling ``record_snapshots`` directly, as the server's daily loop
does, against real PostgreSQL and the network-like fake GitHub API; the burndown is then read
the way the dashboard reads it. Milestone 3 is Pixel's first milestone, created on November 3
and due on December 1.
"""

# AI contribution: 50%

import asyncio
import datetime as dt
from collections.abc import Sequence
from typing import Any, Final

import httpx
import pytest
from fastapi.testclient import TestClient
from githubkit import GitHub

from app.core.config import get_settings
from app.github import client as github_client
from app.github import user_stories
from app.main import app
from app.services.burndown import record_snapshots
from tests.api.courses_support import TwoTeams, run_sql
from tests.api.fill_in_support import story_issue
from tests.api.planning_session_support import (
    MILESTONE_NUMBER,
    REPO,
    PlanningGitHubApi,
    github_milestone,
)

pytest_plugins = ("tests.api.planning_session_support",)

BURNDOWN: Final = f"/api/repos/{REPO}/planning/milestones/{MILESTONE_NUMBER}/burndown"
FIRST_DAY: Final = dt.date(2026, 11, 20)
NEXT_DAY: Final = dt.date(2026, 11, 21)
# A repository registered to Alpha that GitHub no longer lets the App read.
GONE_REPO: Final = "Alpha-Org/Gone"


def points(value: str) -> str:
    """A story body as the issue form writes it, with ``value`` as its story points."""
    return f"### User story\n\nAs a student...\n\n### Story points\n\n{value}\n\n### Risk\n\nLow\n"


def record(on: dt.date) -> None:
    """Record the day ``on`` as the server's daily loop would."""
    asyncio.run(record_snapshots(app.dependency_overrides[get_settings](), on))


def read(client: TestClient, path: str = BURNDOWN) -> dict[str, Any]:
    response = client.get(path)
    assert response.status_code == 200
    body: dict[str, Any] = response.json()
    return body


def day(
    date: dt.date, open_points: int, total: int, added: int = 0, stories: Sequence[int] = ()
) -> dict[str, Any]:
    """One day of the burndown as the API returns it."""
    return {
        "date": date.isoformat(),
        "open_points": open_points,
        "total_points": total,
        "added_points": added,
        "added_stories": list(stories),
    }


@pytest.fixture
def stories(github: PlanningGitHubApi) -> PlanningGitHubApi:
    """Two pointed stories on milestone 3, and one on milestone 4, which has no due date."""
    assert github.issues is not None
    github.issues += [
        story_issue(4, "US-4: Ideas page", points("5"), MILESTONE_NUMBER),
        story_issue(5, "US-5: Export", points("3 points"), MILESTONE_NUMBER),
        story_issue(9, "US-9: Later", points("2"), 4),
    ]
    return github


def close(github: PlanningGitHubApi, number: int) -> None:
    assert github.issues is not None
    next(issue for issue in github.issues if issue["number"] == number)["state"] = "closed"


def test_a_steady_iteration_burns_down_against_the_ideal_line(
    alice: TestClient, teams: TwoTeams, stories: PlanningGitHubApi
) -> None:
    record(FIRST_DAY)
    close(stories, 5)
    record(NEXT_DAY)

    burndown = read(alice)

    assert burndown["milestone_title"] == "Iteration 3"
    assert burndown["days"] == [day(FIRST_DAY, 8, 8), day(NEXT_DAY, 5, 8)]
    # The first milestone starts when it was created.
    assert burndown["ideal"] == {"start": "2026-11-03", "due": "2026-12-01", "points": 8}
    assert burndown["unpointed"] == []
    assert read(teams.instructor) == burndown


def test_a_story_added_partway_through_is_a_scope_jump(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    record(FIRST_DAY)
    assert stories.issues is not None
    stories.issues.append(story_issue(6, "US-6: Team list", points("2"), MILESTONE_NUMBER))
    record(NEXT_DAY)

    burndown = read(alice)

    assert burndown["days"] == [day(FIRST_DAY, 8, 8), day(NEXT_DAY, 10, 10, 2, [6])]
    assert burndown["ideal"]["points"] == 8


def test_a_story_swapped_in_is_a_jump_and_a_re_estimate_is_not(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    record(FIRST_DAY)
    assert stories.issues is not None
    # The same day #5 (3 points) leaves the milestone for #6 (3 points), and #4 goes up to 8.
    stories.issues = [issue for issue in stories.issues if issue["number"] != 5]
    stories.issues.append(story_issue(6, "US-6: Team list", points("3"), MILESTONE_NUMBER))
    next(issue for issue in stories.issues if issue["number"] == 4)["body"] = points("8")
    record(NEXT_DAY)

    assert read(alice)["days"][1] == day(NEXT_DAY, 11, 11, 3, [6])


def test_stories_without_points_are_listed_and_left_out_of_the_points(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    assert stories.issues is not None
    stories.issues += [
        story_issue(7, "US-7: Sort", points("_No response_"), MILESTONE_NUMBER),
        story_issue(8, "US-8: Badge", points("three"), MILESTONE_NUMBER),
    ]
    close(stories, 8)
    record(FIRST_DAY)

    burndown = read(alice)

    assert burndown["days"] == [day(FIRST_DAY, 8, 8)]
    assert burndown["unpointed"] == [
        {
            "number": 7,
            "title": "US-7: Sort",
            "url": "https://github.com/Pixel-Org/App/issues/7",
            "state": "open",
        },
        {
            "number": 8,
            "title": "US-8: Badge",
            "url": "https://github.com/Pixel-Org/App/issues/8",
            "state": "closed",
        },
    ]


def test_a_later_milestone_starts_at_the_previous_due_date(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    stories.milestones.append(
        github_milestone(2, "Iteration 2", due_on="2026-11-17T07:00:00Z", state="closed")
    )
    record(FIRST_DAY)

    assert read(alice)["ideal"]["start"] == "2026-11-17"
    # A closed milestone isn't recorded, and one without a due date has no ideal line.
    assert read(alice, f"/api/repos/{REPO}/planning/milestones/2/burndown")["days"] == []
    undated = read(alice, f"/api/repos/{REPO}/planning/milestones/4/burndown")
    assert undated["days"] == [day(FIRST_DAY, 2, 2)]
    assert undated["ideal"] is None


def test_a_milestone_with_no_snapshot_yet_has_an_empty_burndown(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    assert read(alice) == {
        "milestone_number": MILESTONE_NUMBER,
        "milestone_title": None,
        "days": [],
        "ideal": None,
        "unpointed": [],
    }


def test_recording_the_same_day_again_replaces_it(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    record(FIRST_DAY)
    close(stories, 4)
    record(FIRST_DAY)

    assert read(alice)["days"] == [day(FIRST_DAY, 3, 8)]


class _GoneRepository(httpx.AsyncBaseTransport):
    """The shared fake, except that the App is no longer installed on ``GONE_REPO``."""

    def __init__(self, api: PlanningGitHubApi) -> None:
        self.api = api

    async def handle_async_request(self, request: httpx.Request) -> httpx.Response:
        if request.url.path == f"/repos/{GONE_REPO}/installation":
            return httpx.Response(404, json={"message": "Not Found"})
        return await self.api.handle_async_request(request)

    async def aclose(self) -> None:
        await self.api.aclose()


def test_a_repository_github_cannot_read_does_not_stop_the_others(
    alice: TestClient,
    teams: TwoTeams,
    stories: PlanningGitHubApi,
    database_url: str,
    monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture,
) -> None:
    gone = _GoneRepository(stories)
    monkeypatch.setattr(github_client, "GitHub", lambda auth: GitHub(auth, async_transport=gone))
    run_sql(
        database_url,
        "INSERT INTO repositories (team_id, github_repository_id, full_name) VALUES (%s, %s, %s)",
        (teams.alpha, 701, GONE_REPO),
    )

    record(FIRST_DAY)

    assert read(alice)["days"] == [day(FIRST_DAY, 8, 8)]
    assert f"Could not record the burndown of {GONE_REPO}" in caplog.text


def test_a_student_of_another_team_cannot_read_it(
    bob: TestClient, stories: PlanningGitHubApi
) -> None:
    record(FIRST_DAY)

    assert bob.get(BURNDOWN).status_code == 403


def test_a_milestone_with_too_many_stories_is_skipped_and_the_others_recorded(
    alice: TestClient,
    stories: PlanningGitHubApi,
    monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture,
) -> None:
    # Milestone 3 has two stories and milestone 4 one, so only milestone 3 is past the limit.
    monkeypatch.setattr(user_stories, "MAX_USER_STORIES", 1)

    record(FIRST_DAY)

    assert read(alice)["days"] == []
    assert read(alice, f"/api/repos/{REPO}/planning/milestones/4/burndown")["days"] == [
        day(FIRST_DAY, 2, 2)
    ]
    assert f"Milestone {MILESTONE_NUMBER} of {REPO} has too many user stories" in caplog.text
