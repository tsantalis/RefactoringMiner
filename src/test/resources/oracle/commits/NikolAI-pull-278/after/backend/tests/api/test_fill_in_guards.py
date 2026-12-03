"""What "Fill in" refuses, and what happens when the model or GitHub fails (#252).

Through the HTTP API with real PostgreSQL, the fake LLM provider and the fake GitHub API: a
field filled on GitHub after the suggestion keeps its value, a failed suggestion is stored with
a reason and writes nothing, and only the team's students can ask for one or confirm it.
"""

# AI contribution: 50%

import psycopg
import pytest
from fastapi.testclient import TestClient

from app.api.dependencies import get_llm_provider
from app.main import app
from app.providers.errors import LLMUnavailableError
from app.services import fill_in as fill_in_service
from tests.api.courses_support import TwoTeams, run_sql
from tests.api.fill_in_support import (
    PARTLY_FILLED,
    SUGGESTION,
    body_updates,
    confirm_path,
    fill_in_path,
    listed,
    story_issue,
)
from tests.api.planning_session_support import MILESTONE_NUMBER, PlanningGitHubApi
from tests.fakes import FakeProvider, sample_completion

pytest_plugins = ("tests.api.planning_session_support", "tests.api.fill_in_support")


def test_a_field_filled_on_github_after_the_suggestion_keeps_its_value(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))
    assert stories.issues is not None
    story = next(issue for issue in stories.issues if issue["number"] == 4)
    story["body"] = PARTLY_FILLED.replace("### Risk\n\n_No response_", "### Risk\n\nLow")

    response = alice.post(confirm_path(4), json={"story_points": 5, "risk": "Medium"})

    assert response.status_code == 200
    [(number, body)] = body_updates(stories)
    assert number == 4
    assert "### Risk\n\nLow\n" in body
    assert "### Story points\n\n5\n" in body
    assert response.json()["fill_in"]["kept"]["risk"] == "Medium"
    assert response.json()["estimates"]["risk"] == "Low"


@pytest.mark.parametrize(
    ("break_model", "reason"),
    [
        ("unconfigured", "No AI model is configured on this NikolAI server."),
        ("down", "The AI model couldn't be reached. Try again later."),
        ("invalid", "The AI model's answer couldn't be used. Try again."),
    ],
)
def test_a_suggestion_that_fails_is_stored_with_its_reason_and_writes_nothing(
    alice: TestClient,
    stories: PlanningGitHubApi,
    provider: FakeProvider,
    break_model: str,
    reason: str,
) -> None:
    if break_model == "unconfigured":
        app.dependency_overrides[get_llm_provider] = lambda: None
    elif break_model == "down":
        provider.error = LLMUnavailableError("down")
    else:
        provider.completion = sample_completion('{"tasks": [], "story_points": "lots"}')

    response = alice.post(fill_in_path(4))

    assert response.status_code == 200
    assert response.json()["fill_in"]["status"] == "failed"
    assert listed(alice, 4)["fill_in"]["failure_reason"] == reason
    confirmed = alice.post(confirm_path(4), json={"story_points": 5})
    assert confirmed.status_code == 409
    assert body_updates(stories) == []


def test_staff_read_the_stories_but_cannot_fill_in_or_confirm(
    alice: TestClient, teams: TwoTeams, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))

    assert teams.instructor.post(fill_in_path(4)).status_code == 403
    confirmed = teams.instructor.post(confirm_path(4), json={"story_points": 5})

    assert confirmed.status_code == 403
    assert body_updates(stories) == []


@pytest.mark.parametrize(
    ("number", "status", "code"),
    [(5, 409, "nothing_to_fill"), (8, 404, "story_not_found"), (99, 404, "story_not_found")],
    ids=["all-filled", "not-a-story", "missing"],
)
def test_a_story_with_nothing_empty_or_no_story_asks_no_model(
    alice: TestClient,
    stories: PlanningGitHubApi,
    provider: FakeProvider,
    number: int,
    status: int,
    code: str,
) -> None:
    response = alice.post(fill_in_path(number))

    assert response.status_code == status
    assert response.json()["detail"]["code"] == code
    assert provider.calls == []


def test_a_write_github_refuses_can_be_confirmed_again(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))
    stories.update_status = 502

    refused = alice.post(confirm_path(4), json={"story_points": 5})

    assert refused.status_code == 503
    assert refused.json()["detail"]["code"] == "github_unavailable"
    assert listed(alice, 4)["fill_in"]["status"] == "completed"
    stories.update_status = None
    assert alice.post(confirm_path(4), json={"story_points": 5}).status_code == 200
    assert len(body_updates(stories)) == 1


def test_a_second_click_while_suggesting_returns_the_running_one(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider, database_url: str
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))
    run_sql(database_url, "UPDATE story_fill_ins SET status = 'running', suggestion = NULL")

    response = alice.post(fill_in_path(4))

    assert response.status_code == 200
    assert response.json()["fill_in"]["status"] == "running"
    assert len(provider.calls) == 1


@pytest.mark.parametrize(
    ("values", "status"),
    [
        ({"story_points": 0}, 422),
        ({"priority": "Huge"}, 422),
        ({"tasks": [{"text": "4.2 Show who wrote each idea", "ideal_hours": 41}]}, 422),
        ({"story_points": None, "tasks": []}, 409),
    ],
    ids=["points-out-of-range", "unknown-priority", "too-many-hours", "nothing-chosen"],
)
def test_a_confirm_with_no_usable_value_writes_nothing_and_keeps_the_suggestion(
    alice: TestClient,
    stories: PlanningGitHubApi,
    provider: FakeProvider,
    values: dict[str, object],
    status: int,
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))

    response = alice.post(confirm_path(4), json=values)

    assert response.status_code == status
    assert body_updates(stories) == []
    assert listed(alice, 4)["fill_in"]["status"] == "completed"


def test_a_database_failure_after_the_write_is_a_clean_error_saying_github_has_the_values(
    alice: TestClient,
    stories: PlanningGitHubApi,
    provider: FakeProvider,
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    provider.completion = sample_completion(SUGGESTION)
    alice.post(fill_in_path(4))

    async def database_down(*_args: object) -> None:
        raise psycopg.OperationalError("the database went away")

    monkeypatch.setattr(fill_in_service, "save_written", database_down)

    response = alice.post(confirm_path(4), json={"story_points": 5})

    assert response.status_code == 503
    assert response.json()["detail"]["code"] == "database_unavailable"
    assert "may already be on GitHub" in response.json()["detail"]["message"]
    assert len(body_updates(stories)) == 1


def test_a_task_too_long_to_suggest_is_named_not_called_filled(
    alice: TestClient, stories: PlanningGitHubApi, provider: FakeProvider
) -> None:
    long_task = "Build " + "the page " * 60
    body = (
        f"### Tasks (with ideal time)\n\n- [ ] {long_task}\n\n"
        "### Story points\n\n3\n\n### Priority\n\nLow\n\n### Risk\n\nLow\n"
    )
    assert stories.issues is not None
    stories.issues.append(story_issue(9, "US-9: A long task", body, MILESTONE_NUMBER))

    response = alice.post(fill_in_path(9))

    assert response.status_code == 409
    assert response.json()["detail"]["code"] == "task_too_long"
    assert "too long" in response.json()["detail"]["message"]
    assert provider.calls == []
    assert listed(alice, 9)["empty"]["tasks_too_long"] is True
