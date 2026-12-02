"""Setting confirmed estimates on the Projects board where NikolAI can reach it (#253).

Through the HTTP API with real PostgreSQL, the fake LLM provider and the fake GitHub API, which
answers GraphQL about the boards story #4 is on. A board the App can reach gets the values the
confirm wrote into the issue text; for any other, the answer carries the values to copy.
Story #4 already has a priority, so the confirm writes story points and risk only.
"""

# AI contribution: 50%

from typing import Any, Final

import pytest
from fastapi.testclient import TestClient

from tests.api.fill_in_support import SUGGESTION, body_updates, confirm_path, fill_in_path, listed
from tests.api.planning_session_support import PlanningGitHubApi
from tests.fake_projects_api import FakeBoard, FakeField, level_field
from tests.fakes import FakeProvider, sample_completion

pytest_plugins = ("tests.api.planning_session_support", "tests.api.fill_in_support")

CONFIRMED: Final = {"story_points": 8, "priority": "Low", "risk": "Medium"}
NOTHING: Final[dict[str, Any]] = {"story_points": None, "priority": None, "risk": None, "tasks": []}
TO_COPY: Final = {**NOTHING, "story_points": 8, "risk": "Medium"}


def board(
    *, filled: frozenset[str] = frozenset(), reachable: bool = True, failing: str | None = None
) -> FakeBoard:
    """The team's board, with the course's three estimate fields."""
    fields = [FakeField("Story points"), level_field("Priority"), level_field("Risk")]
    return FakeBoard(
        "Pixel planning",
        fields,
        filled=set(filled),
        reachable=reachable,
        failing={failing} if failing else set(),
    )


def confirm(client: TestClient, provider: FakeProvider) -> dict[str, Any]:
    """Ask for story #4's suggestion and confirm ``CONFIRMED``; the stored board result."""
    provider.completion = sample_completion(SUGGESTION)
    assert client.post(fill_in_path(4)).status_code == 200
    response = client.post(confirm_path(4), json=CONFIRMED)
    assert response.status_code == 200
    result: dict[str, Any] = response.json()["fill_in"]["board"]
    return result


def test_a_board_nikolai_can_reach_gets_the_written_values(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    stories.projects.boards = [board()]

    result = confirm(alice, provider)

    assert stories.projects.mutations == [
        ("Pixel planning", "Story points", {"number": 8}),
        ("Pixel planning", "Risk", {"singleSelectOptionId": "PVT_Pixel_planning-Risk-Medium"}),
    ]
    assert result == {
        "boards": [
            {
                "title": "Pixel planning",
                "url": stories.projects.boards[0].url,
                "written": ["story_points", "risk"],
                "kept": [],
            }
        ],
        "to_copy": NOTHING,
        "reason": None,
    }
    assert listed(alice, 4)["fill_in"]["board"] == result


def test_a_board_that_refuses_the_app_leaves_the_values_to_copy(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    stories.projects.boards = [board(reachable=False)]

    result = confirm(alice, provider)

    assert stories.projects.mutations == []
    assert [number for number, _ in body_updates(stories)] == [4]
    assert result == {"boards": [], "to_copy": TO_COPY, "reason": "no_board"}


def test_a_story_on_no_board_leaves_the_values_to_copy(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    result = confirm(alice, provider)

    assert result == {"boards": [], "to_copy": TO_COPY, "reason": "not_on_board"}
    assert listed(alice, 4)["fill_in"]["board"] == result


def test_a_field_the_board_already_has_is_left_alone(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    stories.projects.boards = [board(filled=frozenset({"Story points"}))]

    result = confirm(alice, provider)

    assert [name for _, name, _ in stories.projects.mutations] == ["Risk"]
    assert result["boards"][0]["written"] == ["risk"]
    assert result["boards"][0]["kept"] == ["story_points"]
    assert result["to_copy"] == NOTHING


def test_a_field_github_refuses_to_set_is_left_to_copy_and_the_rest_is_set(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    stories.projects.boards = [board(failing="Story points")]

    result = confirm(alice, provider)

    assert [name for _, name, _ in stories.projects.mutations] == ["Risk"]
    assert result["boards"][0]["written"] == ["risk"]
    assert result["to_copy"] == {**NOTHING, "story_points": 8}
    assert result["reason"] == "failed"


def test_a_board_without_a_matching_field_or_option_leaves_that_value_to_copy(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    fields = [FakeField("story  POINTS", data_type="TEXT"), FakeField("Risk", options=["High"])]
    stories.projects.boards = [FakeBoard("Pixel planning", fields)]

    result = confirm(alice, provider)

    assert stories.projects.mutations == [("Pixel planning", "story  POINTS", {"text": "8"})]
    assert result["to_copy"] == {**NOTHING, "risk": "Medium"}
    assert result["reason"] == "fields_missing"


@pytest.mark.parametrize("status", [502, 403])
def test_boards_github_wont_list_leave_every_value_to_copy_and_the_text_written(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider, status: int
) -> None:
    stories.projects.boards = [board()]
    stories.projects.status = status

    result = confirm(alice, provider)

    assert [number for number, _ in body_updates(stories)] == [4]
    assert result == {"boards": [], "to_copy": TO_COPY, "reason": "failed"}


def test_a_board_nikolai_cant_reach_beside_one_it_can_still_leaves_the_values_to_copy(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    personal = FakeBoard("Alice's board", [FakeField("Story points")], reachable=False)
    stories.projects.boards = [board(), personal]

    result = confirm(alice, provider)

    assert [title for title, _, _ in stories.projects.mutations] == ["Pixel planning"] * 2
    assert [each["title"] for each in result["boards"]] == ["Pixel planning"]
    assert result["to_copy"] == TO_COPY
    assert result["reason"] == "no_board"


def test_a_hidden_board_is_the_reason_even_beside_a_board_missing_a_field(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    no_risk = FakeBoard("No risk", [FakeField("Story points")])
    hidden = FakeBoard("Alice's board", [FakeField("Story points")], reachable=False)
    stories.projects.boards = [no_risk, hidden]

    result = confirm(alice, provider)

    assert result["boards"][0]["written"] == ["story_points"]
    assert result["to_copy"] == TO_COPY
    assert result["reason"] == "no_board"
