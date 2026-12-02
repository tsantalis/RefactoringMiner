"""Shared setup for the planning session API tests (#246).

Pixel (alice) owns ``Pixel-Org/App``. Its milestones and brainstorm issues come from the
network-like fake GitHub API, the questions from ``FakeProvider``, and the course requirements
from the same API an instructor uses. No test needs an API key or a real GitHub token.
"""

# AI contribution: 50%

import json
import re
from collections.abc import Sequence
from typing import Any, Final
from uuid import uuid4

import httpx
import pytest
from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from fastapi.testclient import TestClient
from githubkit import GitHub
from pydantic import SecretStr

from app.api.dependencies import get_llm_provider
from app.core.config import Settings, get_settings
from app.github import client as github_client
from app.main import app
from app.services.sessions import SESSION_COOKIE
from tests.api.courses_support import ORIGIN, SignIn, TwoTeams, course_with_two_teams, run_sql
from tests.fake_github_api import GitHubApi, github_issue
from tests.fakes import FakeProvider, sample_completion

_MILESTONE: Final = re.compile(r"/repos/[^/]+/[^/]+/milestones/(\d+)")
_MILESTONE_LIST: Final = re.compile(r"/repos/[^/]+/[^/]+/milestones")

REPO = "Pixel-Org/App"
GITHUB_REPO_ID = 700
PLANNING_SESSIONS = f"/api/repos/{REPO}/planning/sessions"
OPTIONS = "/api/teams/{team_id}/planning/sessions/options"
MILESTONE_NUMBER = 3
ISSUE_NUMBERS = (21, 25)
PROJECT_REQUIREMENTS = "Students sign in with GitHub."
COURSE_REQUIREMENTS = "Each story has acceptance criteria."

BRAINSTORM_BODIES = {
    21: "As a student I want to see my team's ideas so that we can plan them.",
    25: "As a student I want to export the plan so that I can share it.",
}


def github_milestone(number: int, title: str, due_on: str | None = None) -> dict[str, Any]:
    """The milestone fields the planning reader uses."""
    return {"number": number, "title": title, "state": "open", "due_on": due_on}


class PlanningGitHubApi(GitHubApi):
    """The shared GitHub fake plus the milestone endpoints planning reads."""

    def __init__(
        self, milestones: list[dict[str, Any]], issues: list[dict[str, Any]] | None = None
    ) -> None:
        super().__init__(b"", issues=issues)
        self.milestones = milestones

    def _backlog(self, request: httpx.Request) -> httpx.Response | None:
        path = request.url.path
        single = _MILESTONE.fullmatch(path)
        if single is not None and request.method == "GET":
            number = int(single.group(1))
            found = next((item for item in self.milestones if item["number"] == number), None)
            if found is None:
                return httpx.Response(404, json={"message": "Not Found"})
            return httpx.Response(200, json=found)
        if _MILESTONE_LIST.fullmatch(path) and request.method == "GET":
            state = request.url.params.get("state", "open")
            matching = [item for item in self.milestones if state in ("all", item["state"])]
            return httpx.Response(200, json=matching)
        return super()._backlog(request)


def reply(*texts: str) -> str:
    """A model reply with one two-option question per ``texts`` item."""
    return json.dumps(
        {
            "questions": [
                {
                    "text": text,
                    "options": ["First option", "Second option"],
                    "recommended": 1,
                }
                for text in texts
            ]
        }
    )


def answer_body(round_view: dict[str, Any], *free_texts: str) -> dict[str, Any]:
    """Choose each question's recommended option; the last questions get ``free_texts``."""
    questions = round_view["questions"]
    free_from = len(questions) - len(free_texts)
    answers: list[dict[str, Any]] = []
    for index, question in enumerate(questions):
        if index >= free_from:
            answers.append(
                {"question_id": question["id"], "free_text": free_texts[index - free_from]}
            )
        else:
            answers.append({"question_id": question["id"], "choice": question["recommended"]})
    return {"answers": answers}


@pytest.fixture
def teams(sign_in: SignIn, database_url: str) -> TwoTeams:
    teams = course_with_two_teams(sign_in)
    run_sql(
        database_url,
        """INSERT INTO repositories (team_id, github_repository_id, full_name)
           VALUES (%s, %s, %s)""",
        (teams.pixel, GITHUB_REPO_ID, REPO),
    )
    return teams


@pytest.fixture
def alice(sign_in: SignIn, teams: TwoTeams) -> TestClient:
    return sign_in("alice")


@pytest.fixture
def bob(sign_in: SignIn, teams: TwoTeams) -> TestClient:
    return sign_in("bob")


@pytest.fixture(scope="module")
def app_private_key() -> str:
    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    return key.private_bytes(
        serialization.Encoding.PEM,
        serialization.PrivateFormat.TraditionalOpenSSL,
        serialization.NoEncryption(),
    ).decode()


@pytest.fixture
def github(
    monkeypatch: pytest.MonkeyPatch,
    sign_in: SignIn,
    course_settings: Settings,
    app_private_key: str,
) -> PlanningGitHubApi:
    api = PlanningGitHubApi(
        milestones=[
            github_milestone(MILESTONE_NUMBER, "Iteration 3", due_on="2026-12-01T07:00:00Z"),
            github_milestone(4, "Iteration 4"),
        ],
        issues=[
            github_issue(
                number,
                f"Idea {number}",
                label="brainstorm",
                body=BRAINSTORM_BODIES[number],
            )
            for number in ISSUE_NUMBERS
        ],
    )
    settings = course_settings.model_copy(
        update={"github_app_id": "1", "github_private_key": SecretStr(app_private_key)}
    )
    app.dependency_overrides[get_settings] = lambda: settings
    monkeypatch.setattr(github_client, "GitHub", lambda auth: GitHub(auth, async_transport=api))
    return api


@pytest.fixture
def provider(sign_in: SignIn) -> FakeProvider:
    fake = FakeProvider(
        planning_session=sample_completion(reply("What should the first screen show?"))
    )
    app.dependency_overrides[get_llm_provider] = lambda: fake
    return fake


@pytest.fixture
def requirements(teams: TwoTeams) -> None:
    saved = teams.instructor.put(
        f"/api/courses/{teams.course_id}/project-requirements",
        json={"text": PROJECT_REQUIREMENTS},
    )
    assert saved.status_code == 200
    course = teams.instructor.put(
        f"/api/courses/{teams.course_id}/course-requirements",
        json={"text": COURSE_REQUIREMENTS},
    )
    assert course.status_code == 200


async def signed_in(client: TestClient) -> httpx.AsyncClient:
    """An async client with the user's session cookie, for the concurrency tests."""
    return httpx.AsyncClient(
        transport=httpx.ASGITransport(app=app),
        base_url="https://testserver",
        headers={"Origin": ORIGIN},
        cookies={SESSION_COOKIE: client.cookies[SESSION_COOKIE]},
    )


def planning_session_path(planning_session_id: str) -> str:
    """The URL a teammate reads a planning session from."""
    return f"{PLANNING_SESSIONS}/{planning_session_id}"


def round_path(planning_session_id: str, number: int, action: str) -> str:
    """The URL for one route of one round of a planning session."""
    return f"{planning_session_path(planning_session_id)}/rounds/{number}/{action}"


def start_body(*numbers: int) -> dict[str, Any]:
    """The start request for ``MILESTONE_NUMBER`` and the given brainstorm issue numbers."""
    return {
        "milestone_number": MILESTONE_NUMBER,
        "brainstorm_issue_numbers": list(numbers or ISSUE_NUMBERS),
    }


def prompt_text(provider: FakeProvider) -> str:
    """The whole grounded prompt, as the model saw it."""
    return "\n".join(
        message.content for call in provider.planning_session_calls for message in call
    )


def last_prompt(provider: FakeProvider) -> str:
    """The prompt of the latest round, so a test can see what that round was grounded in."""
    return "\n".join(message.content for message in provider.planning_session_calls[-1])


def next_round_path(planning_session_id: str) -> str:
    """The URL that asks NikolAI to write the next round of an interview."""
    return f"{planning_session_path(planning_session_id)}/rounds/next"


def share_path(planning_session_id: str, action: str) -> str:
    """The URL for a teammate taking over or abandoning a planning session."""
    return f"{planning_session_path(planning_session_id)}/{action}"


def listed_numbers(view: dict[str, Any]) -> Sequence[int]:
    """The issue numbers in a planning session view, for compact assertions."""
    return [issue["number"] for issue in view["issues"]]


def foreign_stale_round(database_url: str, team_id: str, driver_id: str) -> str:
    """A planning session in another team's repository, with a stale running round."""
    repository_id = str(uuid4())
    planning_session_id = str(uuid4())
    run_sql(
        database_url,
        """INSERT INTO repositories (id, team_id, github_repository_id, full_name)
           VALUES (%s, %s, %s, %s)""",
        (repository_id, team_id, 701, "Alpha-Org/Other"),
    )
    run_sql(
        database_url,
        """INSERT INTO planning_sessions
           (id, repository_id, milestone_number, milestone_title, driver_user_id)
           VALUES (%s, %s, %s, %s, %s)""",
        (planning_session_id, repository_id, MILESTONE_NUMBER, "Iteration 3", driver_id),
    )
    run_sql(
        database_url,
        """INSERT INTO planning_rounds
           (planning_session_id, number, requested_by_user_id, created_at)
           VALUES (%s, 1, %s, now() - interval '1 day')""",
        (planning_session_id, driver_id),
    )
    return planning_session_id


def round_status(database_url: str, planning_session_id: str) -> str:
    """The stored status of a planning session's only round."""
    return str(
        run_sql(
            database_url,
            "SELECT status FROM planning_rounds WHERE planning_session_id = %s",
            (planning_session_id,),
        )[0]["status"]
    )
