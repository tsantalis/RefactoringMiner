"""Suggesting a story's missing estimates and writing the ones a student confirms (#252).

These tests go through the HTTP API with real PostgreSQL, the fake LLM provider and the
network-like fake GitHub API. They check what the student sees and what reaches GitHub: only
empty fields are suggested and written, nothing is written before the student confirms, and a
field filled on GitHub in between is left alone.
"""

# AI contribution: 50%

from fastapi.testclient import TestClient

from tests.api.courses_support import TwoTeams
from tests.api.fill_in_support import (
    PARTLY_FILLED,
    STORIES_PATH,
    SUGGESTION,
    body_updates,
    confirm_path,
    fill_in_path,
    listed,
)
from tests.api.planning_session_support import PlanningGitHubApi
from tests.fakes import FakeProvider, sample_completion

pytest_plugins = ("tests.api.planning_session_support", "tests.api.fill_in_support")


def test_lists_the_milestones_stories_with_their_empty_fields(
    alice: TestClient, teams: TwoTeams, stories: PlanningGitHubApi
) -> None:
    response = alice.get(STORIES_PATH)

    assert response.status_code == 200
    listed = response.json()["stories"]
    assert [story["number"] for story in listed] == [4, 5, 6]
    first = listed[0]
    assert first["title"] == "US-4: Ideas page"
    assert first["url"] == "https://github.com/Pixel-Org/App/issues/4"
    assert first["estimates"]["priority"] == "High"
    assert first["empty"] == {
        "story_points": True,
        "priority": False,
        "risk": True,
        "tasks": ["4.2 Show who wrote each idea"],
        "tasks_too_long": False,
    }
    assert first["fill_in"] is None
    assert listed[1]["empty"]["tasks"] == []
    assert teams.instructor.get(STORIES_PATH).status_code == 200


def test_a_student_of_another_team_cannot_list_them(
    bob: TestClient, stories: PlanningGitHubApi
) -> None:
    assert bob.get(STORIES_PATH).status_code == 403


def test_fill_in_suggests_only_the_empty_fields_and_writes_nothing(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    provider.completion = sample_completion(SUGGESTION)

    response = alice.post(fill_in_path(4))

    assert response.status_code == 200
    fill_in = response.json()["fill_in"]
    assert fill_in["status"] == "completed"
    assert fill_in["suggestion"] == {
        "story_points": 5,
        "priority": None,
        "risk": "Medium",
        "tasks": [{"text": "4.2 Show who wrote each idea", "ideal_hours": 2}],
    }
    assert body_updates(stories) == []
    assert listed(alice, 4)["fill_in"]["suggestion"] == fill_in["suggestion"]
    _system, user = provider.calls[0]
    assert "<description>### User story\n\nAs a student, I want to see" in user.content


def test_confirm_writes_the_edited_values_into_the_empty_fields_only(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))
    edited = {
        "story_points": 8,
        "priority": "Low",
        "risk": "Medium",
        "tasks": [{"text": "4.2 Show who wrote each idea", "ideal_hours": 3}],
    }

    response = alice.post(confirm_path(4), json=edited)

    assert response.status_code == 200
    assert body_updates(stories) == [
        (
            4,
            PARTLY_FILLED.replace("### Story points\n\n_No response_", "### Story points\n\n8")
            .replace("### Risk\n\n_No response_", "### Risk\n\nMedium")
            .replace("4.2 Show who wrote each idea\n", "4.2 Show who wrote each idea (3h)\n"),
        )
    ]
    view = response.json()
    assert view["fill_in"]["status"] == "written"
    assert view["fill_in"]["written"] == {**edited, "priority": None}
    assert view["fill_in"]["kept"] == {
        "story_points": None,
        "priority": "Low",
        "risk": None,
        "tasks": [],
    }
    assert view["estimates"]["priority"] == "High"
    assert view["empty"] == {
        "story_points": False,
        "priority": False,
        "risk": False,
        "tasks": [],
        "tasks_too_long": False,
    }


def test_nothing_is_written_without_a_suggestion_to_confirm(
    alice: TestClient, stories: PlanningGitHubApi
) -> None:
    response = alice.post(confirm_path(4), json={"story_points": 8})

    assert response.status_code == 409
    assert response.json()["detail"]["code"] == "fill_in_not_confirmable"
    assert body_updates(stories) == []
