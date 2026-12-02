"""Sharing a planning session with teammates (#247).

These tests go through the HTTP API with real PostgreSQL, the fake GitHub API and ``FakeProvider``:
a takeover changes who drives but not who answered, and abandoning releases the claims another
planning session needs.
"""

# AI contribution: 50%

import asyncio
import logging

import pytest
from fastapi.testclient import TestClient

from tests.api.courses_support import TwoTeams
from tests.api.planning_session_support import (
    OPTIONS,
    PLANNING_SESSIONS,
    REPO,
    answer_body,
    next_round_path,
    planning_session_path,
    reply,
    round_path,
    share_path,
    signed_in,
    start_body,
)
from tests.fake_github_api import GitHubApi
from tests.fakes import FakeProvider, sample_completion

pytest_plugins = ("tests.api.planning_session_support",)


@pytest.mark.usefixtures("requirements")
def test_a_teammate_can_take_over_and_answers_keep_their_author(
    alice: TestClient,
    bob: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
) -> None:
    added = teams.instructor.post(
        f"/api/courses/{teams.course_id}/teams/{teams.pixel}/members",
        json={"github_login": "bob"},
    )
    assert added.status_code == 200, added.text
    provider.planning_session = sample_completion(reply("Which screen?"))
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    view = started.json()
    planning_session_id = view["planning_session_id"]
    answered = alice.post(
        round_path(planning_session_id, 1, "answers"),
        json=answer_body(view["round"], "Keep my wording"),
    )
    assert answered.status_code == 200, answered.text

    takeover = bob.post(share_path(planning_session_id, "takeover"))

    assert takeover.status_code == 200, takeover.text
    taken = takeover.json()
    assert taken["driver"]["login"] == "bob"
    assert taken["driver"]["id"] != view["driver"]["id"]
    assert taken["round"]["answers"][0]["answered_by"] == "alice"
    assert alice.get(planning_session_path(planning_session_id)).json()["driver"]["login"] == "bob"


@pytest.mark.usefixtures("requirements")
def test_abandoning_releases_the_brainstorm_issues_for_another_planning_session(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
) -> None:
    started = alice.post(PLANNING_SESSIONS, json=start_body(21, 25))
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    conflict = alice.post(PLANNING_SESSIONS, json=start_body(21))
    assert conflict.status_code == 409, conflict.text

    abandoned = alice.post(share_path(planning_session_id, "abandon"))

    assert abandoned.status_code == 200, abandoned.text
    assert abandoned.json()["status"] == "abandoned"
    options = alice.get(OPTIONS.format(team_id=teams.pixel))
    assert options.status_code == 200, options.text
    issues = next(
        item for item in options.json()["repositories"] if item["full_name"] == "Pixel-Org/App"
    )
    assert all(item["planning_session_id"] is None for item in issues["brainstorm_issues"])

    again = alice.post(share_path(planning_session_id, "abandon"))
    assert again.status_code == 409, again.text
    assert again.json()["detail"]["code"] == "planning_session_abandoned"

    released = alice.post(PLANNING_SESSIONS, json=start_body(21, 25))
    assert released.status_code == 200, released.text
    assert released.json()["planning_session_id"] != planning_session_id


@pytest.mark.usefixtures("requirements")
def test_an_abandoned_planning_session_refuses_further_writes(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    provider.planning_session = sample_completion(reply("Which screen?"))
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    view = started.json()
    planning_session_id = view["planning_session_id"]
    abandoned = alice.post(share_path(planning_session_id, "abandon"))
    assert abandoned.status_code == 200, abandoned.text

    refused = (
        alice.post(round_path(planning_session_id, 1, "answers"), json=answer_body(view["round"])),
        alice.post(round_path(planning_session_id, 1, "retry")),
        alice.post(next_round_path(planning_session_id)),
    )

    for response in refused:
        assert response.status_code == 409, response.text
        assert response.json()["detail"]["code"] == "planning_session_abandoned"


@pytest.mark.usefixtures("requirements")
async def test_abandoning_during_a_next_round_refuses_the_finished_write(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    caplog: pytest.LogCaptureFixture,
) -> None:
    caplog.set_level(logging.INFO)
    provider.planning_session = sample_completion(reply("Which screen?"))
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    view = started.json()
    planning_session_id = view["planning_session_id"]
    answered = alice.post(
        round_path(planning_session_id, 1, "answers"), json=answer_body(view["round"])
    )
    assert answered.status_code == 200, answered.text

    provider.planning_session = sample_completion(reply("What should be left out?"))
    gate = asyncio.Event()
    provider.planning_session_gate = gate
    before = len(provider.planning_session_calls)

    async with await signed_in(alice) as client:
        pending = asyncio.create_task(client.post(next_round_path(planning_session_id)))
        for _ in range(100):
            if len(provider.planning_session_calls) > before:
                break
            await asyncio.sleep(0.05)
        else:
            pytest.fail("the next round never reached the model")
        abandoned = await client.post(share_path(planning_session_id, "abandon"))
        gate.set()
        finished = await pending

    assert abandoned.status_code == 200, abandoned.text
    assert finished.status_code == 409, finished.text
    assert finished.json()["detail"]["code"] == "planning_session_abandoned"
    final = alice.get(planning_session_path(planning_session_id)).json()
    assert final["status"] == "abandoned"
    assert final["round"]["number"] == 2
    assert final["round"]["status"] == "interrupted"
    assert final["round"]["questions"] == []
    assert final["rounds"][0]["questions"][0]["text"] == "Which screen?"
    assert "Dropped a planning round" in caplog.text
    assert REPO in caplog.text
    assert planning_session_id in caplog.text


@pytest.mark.usefixtures("requirements")
def test_takeover_refuses_another_team_and_an_abandoned_planning_session(
    alice: TestClient,
    bob: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
) -> None:
    started = alice.post(PLANNING_SESSIONS, json=start_body(21))
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]

    foreign = bob.post(share_path(planning_session_id, "takeover"))
    assert foreign.status_code == 403, foreign.text

    added = teams.instructor.post(
        f"/api/courses/{teams.course_id}/teams/{teams.pixel}/members",
        json={"github_login": "bob"},
    )
    assert added.status_code == 200, added.text
    abandoned = alice.post(share_path(planning_session_id, "abandon"))
    assert abandoned.status_code == 200, abandoned.text

    refused = bob.post(share_path(planning_session_id, "takeover"))

    assert refused.status_code == 409, refused.text
    assert refused.json()["detail"]["code"] == "planning_session_abandoned"


@pytest.mark.usefixtures("requirements")
def test_staff_can_read_a_planning_session_but_cannot_take_it_over_or_abandon_it(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
) -> None:
    started = alice.post(PLANNING_SESSIONS, json=start_body(21))
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]

    assert teams.instructor.get(planning_session_path(planning_session_id)).status_code == 200
    assert teams.instructor.post(next_round_path(planning_session_id)).status_code == 403
    assert teams.instructor.post(share_path(planning_session_id, "takeover")).status_code == 403
    assert teams.instructor.post(share_path(planning_session_id, "abandon")).status_code == 403
