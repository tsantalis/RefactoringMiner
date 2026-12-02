"""Retries and read guards of a planning session (#246).

These tests go through the HTTP API with real PostgreSQL, the network-like fake GitHub API and
``FakeProvider``: a round fails, is retried, and the next read shows what the team would see.
"""

# AI contribution: 50%

import asyncio
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient

from app.providers.errors import LLMUnavailableError
from tests.api.courses_support import TwoTeams, run_sql
from tests.api.planning_session_support import (
    PLANNING_SESSIONS,
    REPO,
    PlanningGitHubApi,
    answer_body,
    foreign_stale_round,
    last_prompt,
    next_round_path,
    planning_session_path,
    reply,
    round_path,
    round_status,
    signed_in,
    start_body,
)
from tests.fake_github_api import GitHubApi
from tests.fakes import FakeProvider, sample_completion

pytest_plugins = ("tests.api.planning_session_support",)


@pytest.mark.usefixtures("requirements")
def test_a_model_failure_is_stored_with_a_reason_and_can_be_retried(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    provider.planning_session_error = LLMUnavailableError("429 rate limited", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    failed = started.json()["round"]
    assert failed["status"] == "failed"
    assert failed["failure_code"] == "model_unavailable"
    assert "429" not in failed["failure_reason"]
    assert failed["questions"] == []

    provider.planning_session_error = None
    retried = alice.post(round_path(planning_session_id, 1, "retry"))

    assert retried.status_code == 200, retried.text
    round_view = retried.json()["round"]
    assert round_view["number"] == 2
    assert round_view["status"] == "completed"
    assert len(round_view["questions"]) == 1


@pytest.mark.usefixtures("requirements")
def test_a_retry_keeps_the_answers_from_earlier_rounds(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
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

    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    failed = alice.post(next_round_path(planning_session_id))
    assert failed.status_code == 200, failed.text
    assert failed.json()["round"]["status"] == "failed"

    provider.planning_session_error = None
    retried = alice.post(round_path(planning_session_id, 2, "retry"))

    assert retried.status_code == 200, retried.text
    assert retried.json()["round"]["number"] == 3
    assert retried.json()["round"]["status"] == "completed"
    prompt = last_prompt(provider)
    assert "Which screen?" in prompt
    assert "Keep my wording" in prompt


@pytest.mark.usefixtures("requirements")
def test_a_github_failure_during_retry_is_stored_with_a_reason(
    alice: TestClient,
    github: PlanningGitHubApi,
    provider: FakeProvider,
    caplog: pytest.LogCaptureFixture,
) -> None:
    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    provider.planning_session_error = None
    calls = len(provider.planning_session_calls)
    github.issue_status = 503

    retried = alice.post(round_path(planning_session_id, 1, "retry"))

    assert retried.status_code == 200, retried.text
    failed = retried.json()["round"]
    assert failed["status"] == "failed"
    assert failed["failure_code"] == "github_unavailable"
    assert failed["failure_reason"]
    assert failed["questions"] == []
    assert len(provider.planning_session_calls) == calls
    assert REPO in caplog.text


@pytest.mark.usefixtures("requirements")
def test_an_unusable_model_reply_is_stored_not_shown_as_a_partial_round(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    provider.planning_session = sample_completion("a confident but unparseable answer")

    view = alice.post(PLANNING_SESSIONS, json=start_body()).json()

    assert view["round"]["status"] == "failed"
    assert view["round"]["failure_code"] == "invalid_reply"
    assert view["round"]["questions"] == []


@pytest.mark.usefixtures("requirements")
async def test_a_second_submit_while_a_round_is_running_gets_that_round(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    gate = asyncio.Event()
    provider.planning_session_gate = gate
    before = len(provider.planning_session_calls)

    async with await signed_in(alice) as client:
        first = asyncio.create_task(client.post(PLANNING_SESSIONS, json=start_body()))
        for _ in range(100):
            if len(provider.planning_session_calls) > before:
                break
            await asyncio.sleep(0.05)
        else:
            pytest.fail("the first planning session never reached the model")

        second = await client.post(PLANNING_SESSIONS, json=start_body())
        gate.set()
        answered = await first

    assert second.status_code == 200, second.text
    assert second.json()["round"]["status"] == "running"
    assert answered.status_code == 200, answered.text
    assert answered.json()["round"]["status"] == "completed"
    assert len(provider.planning_session_calls) == before + 1


@pytest.mark.usefixtures("requirements")
async def test_a_second_retry_while_a_round_is_running_gets_that_round(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    provider.planning_session_error = None
    gate = asyncio.Event()
    provider.planning_session_gate = gate
    before = len(provider.planning_session_calls)

    async with await signed_in(alice) as client:
        first = asyncio.create_task(client.post(round_path(planning_session_id, 1, "retry")))
        for _ in range(100):
            if len(provider.planning_session_calls) > before:
                break
            await asyncio.sleep(0.05)
        else:
            pytest.fail("the retried planning round never reached the model")

        second = await client.post(round_path(planning_session_id, 1, "retry"))
        gate.set()
        answered = await first

    assert second.status_code == 200, second.text
    assert second.json()["round"]["status"] == "running"
    assert answered.status_code == 200, answered.text
    assert answered.json()["round"]["number"] == 2
    assert answered.json()["round"]["status"] == "completed"
    assert len(provider.planning_session_calls) == before + 1


@pytest.mark.usefixtures("requirements")
def test_invalid_answers_are_refused_without_saving_a_partial_round(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    question_id = started.json()["round"]["questions"][0]["id"]

    bad_bodies = [
        {"answers": [{"question_id": str(uuid4()), "choice": 1}]},
        {"answers": [{"question_id": question_id, "choice": 1, "free_text": "both"}]},
        {"answers": [{"question_id": question_id}]},
        {"answers": [{"question_id": question_id, "choice": 99}]},
        {"answers": [{"question_id": question_id, "choice": 3}]},
        {"answers": [{"question_id": question_id, "free_text": "   "}]},
        {"answers": [{"question_id": question_id, "free_text": "x" * 2_001}]},
        {
            "answers": [
                {"question_id": question_id, "choice": 1},
                {"question_id": question_id, "choice": 2},
            ]
        },
    ]
    for body in bad_bodies:
        response = alice.post(round_path(planning_session_id, 1, "answers"), json=body)
        assert response.status_code == 400, (body, response.text)

    assert alice.get(planning_session_path(planning_session_id)).json()["round"]["answers"] == []


@pytest.mark.usefixtures("requirements")
def test_a_stale_running_round_is_interrupted_before_a_retry(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    database_url: str,
) -> None:
    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    driver_id = run_sql(
        database_url,
        "SELECT driver_user_id FROM planning_sessions WHERE id = %s",
        (planning_session_id,),
    )[0]["driver_user_id"]
    run_sql(
        database_url,
        """INSERT INTO planning_rounds
           (planning_session_id, number, requested_by_user_id, created_at)
           VALUES (%s, 2, %s, now() - interval '1 day')""",
        (planning_session_id, driver_id),
    )

    provider.planning_session_error = None
    retried = alice.post(round_path(planning_session_id, 2, "retry"))

    assert retried.status_code == 200, retried.text
    assert retried.json()["round"]["number"] == 3
    statuses = run_sql(
        database_url,
        "SELECT number, status FROM planning_rounds WHERE planning_session_id = %s ORDER BY number",
        (planning_session_id,),
    )
    assert [(row["number"], row["status"]) for row in statuses] == [
        (1, "failed"),
        (2, "interrupted"),
        (3, "completed"),
    ]


@pytest.mark.usefixtures("requirements")
def test_a_stuck_running_round_is_interrupted_when_read_and_can_be_retried(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    database_url: str,
) -> None:
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    driver_id = run_sql(
        database_url,
        "SELECT driver_user_id FROM planning_sessions WHERE id = %s",
        (planning_session_id,),
    )[0]["driver_user_id"]
    run_sql(
        database_url,
        """INSERT INTO planning_rounds
           (planning_session_id, number, requested_by_user_id, created_at)
           VALUES (%s, 2, %s, now() - interval '1 day')""",
        (planning_session_id, driver_id),
    )

    read = alice.get(planning_session_path(planning_session_id))

    assert read.status_code == 200, read.text
    assert read.json()["round"]["number"] == 2
    assert read.json()["round"]["status"] == "interrupted"

    retried = alice.post(round_path(planning_session_id, 2, "retry"))

    assert retried.status_code == 200, retried.text
    assert retried.json()["round"]["number"] == 3
    assert retried.json()["round"]["status"] == "completed"


@pytest.mark.usefixtures("requirements")
def test_an_older_round_cannot_be_retried_after_a_newer_one_finished(
    alice: TestClient, github: GitHubApi, provider: FakeProvider
) -> None:
    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    planning_session_id = started.json()["planning_session_id"]
    provider.planning_session_error = None
    retried = alice.post(round_path(planning_session_id, 1, "retry"))
    assert retried.status_code == 200, retried.text

    again = alice.post(round_path(planning_session_id, 1, "retry"))

    assert again.status_code == 409, again.text
    assert again.json()["detail"]["code"] == "round_not_retryable"


@pytest.mark.usefixtures("requirements")
def test_reading_another_repository_does_not_mark_its_stale_rounds(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
    database_url: str,
) -> None:
    driver_id = run_sql(database_url, "SELECT id FROM users WHERE github_login = 'alice'")[0]["id"]
    foreign_id = foreign_stale_round(database_url, teams.alpha, str(driver_id))

    response = alice.get(planning_session_path(foreign_id))

    assert response.status_code == 404, response.text
    assert round_status(database_url, foreign_id) == "running"


@pytest.mark.usefixtures("requirements")
def test_retrying_another_repository_does_not_mark_its_stale_rounds(
    alice: TestClient,
    github: GitHubApi,
    provider: FakeProvider,
    teams: TwoTeams,
    database_url: str,
) -> None:
    driver_id = run_sql(database_url, "SELECT id FROM users WHERE github_login = 'alice'")[0]["id"]
    foreign_id = foreign_stale_round(database_url, teams.alpha, str(driver_id))

    response = alice.post(round_path(foreign_id, 1, "retry"))

    assert response.status_code == 404, response.text
    assert round_status(database_url, foreign_id) == "running"


@pytest.mark.usefixtures("requirements")
def test_a_milestone_closed_during_retry_is_stored_with_its_own_code(
    alice: TestClient,
    github: PlanningGitHubApi,
    provider: FakeProvider,
    caplog: pytest.LogCaptureFixture,
) -> None:
    provider.planning_session_error = LLMUnavailableError("temporarily down", retryable=True)
    started = alice.post(PLANNING_SESSIONS, json=start_body())
    assert started.status_code == 200, started.text
    planning_session_id = started.json()["planning_session_id"]
    provider.planning_session_error = None
    github.milestones[0]["state"] = "closed"

    retried = alice.post(round_path(planning_session_id, 1, "retry"))

    assert retried.status_code == 200, retried.text
    failed = retried.json()["round"]
    assert failed["failure_code"] == "milestone_closed"
    assert failed["failure_reason"]
    assert REPO in caplog.text
    assert planning_session_id in caplog.text
