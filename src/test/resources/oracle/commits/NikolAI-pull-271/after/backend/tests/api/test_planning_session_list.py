"""The Planning sessions list (#247).

A teammate sees every planning session of the team with the state and driver they can act on;
planning sessions from another team are not part of the list. The fake GitHub API and
``FakeProvider`` keep the test at the HTTP seam the dashboard uses.
"""

# AI contribution: 50%

import pytest
from fastapi.testclient import TestClient

from tests.api.courses_support import TwoTeams, run_sql
from tests.api.planning_session_support import (
    MILESTONE_NUMBER,
    OPTIONS,
    PLANNING_SESSIONS,
    REPO,
    foreign_stale_round,
    share_path,
    start_body,
)
from tests.fake_github_api import GitHubApi
from tests.fakes import FakeProvider

pytest_plugins = ("tests.api.planning_session_support",)


@pytest.mark.usefixtures("requirements")
def test_options_lists_sessions_with_milestone_driver_and_state(
    alice: TestClient,
    bob: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
    database_url: str,
) -> None:
    added = teams.instructor.post(
        f"/api/courses/{teams.course_id}/teams/{teams.pixel}/members",
        json={"github_login": "bob"},
    )
    assert added.status_code == 200, added.text
    first = alice.post(PLANNING_SESSIONS, json=start_body(21))
    assert first.status_code == 200, first.text
    first_id = first.json()["planning_session_id"]
    taken = bob.post(share_path(first_id, "takeover"))
    assert taken.status_code == 200, taken.text
    second = bob.post(PLANNING_SESSIONS, json=start_body(25))
    assert second.status_code == 200, second.text
    second_id = second.json()["planning_session_id"]
    abandoned = alice.post(share_path(second_id, "abandon"))
    assert abandoned.status_code == 200, abandoned.text
    driver_id = run_sql(database_url, "SELECT id FROM users WHERE github_login = 'alice'")[0]["id"]
    other_team_id = foreign_stale_round(database_url, teams.alpha, str(driver_id))

    response = alice.get(OPTIONS.format(team_id=teams.pixel))

    assert response.status_code == 200, response.text
    planning_sessions = {
        item["planning_session_id"]: item for item in response.json()["planning_sessions"]
    }
    assert first_id in planning_sessions
    assert second_id in planning_sessions
    assert other_team_id not in planning_sessions
    assert planning_sessions[first_id]["repository"] == REPO
    assert planning_sessions[first_id]["milestone"]["number"] == MILESTONE_NUMBER
    assert planning_sessions[first_id]["driver"]["login"] == "bob"
    assert planning_sessions[first_id]["status"] == "interviewing"
    assert planning_sessions[second_id]["status"] == "abandoned"
