"""The planning interview agent's reply validation (#246).

The reply is what a model wrote after reading student prose, so only what the model may
decide is validated here: the questions, their options and the recommended one. An empty
list says the interview is done; a reply that does not fit the schema is a "couldn't plan"
result, never a partial round.
"""

# AI contribution: 50%

import asyncio
import json

import pytest

from app.agents.base import AgentContext
from app.agents.planning_session import PlanningSessionAgent, parse_questions
from app.providers.errors import LLMResponseError
from tests.fakes import FakeProvider

ROUND = {
    "questions": [
        {
            "text": "What should the first screen show?",
            "options": ["The current team", "A sign-in form", "An empty dashboard"],
            "recommended": 1,
        },
        {
            "text": "Who can edit the settings?",
            "options": ["Every member", "Only the owner"],
            "recommended": 2,
        },
    ]
}


def test_the_prompt_asks_for_the_next_round_and_protects_previous_answers() -> None:
    provider = FakeProvider()
    result = asyncio.run(
        PlanningSessionAgent(provider).run(
            AgentContext(prompt="<previous_rounds>(none)</previous_rounds>")
        )
    )
    system, user = provider.planning_session_calls[0]

    assert result.prompt_version == "planning-session-v2"
    assert "Ask the team the next round" in system.content
    assert "<previous_rounds>" in system.content
    assert "who answered" in system.content
    assert "Do not ask again about points already answered" in system.content
    assert "Write the next round" in user.content


def test_no_questions_means_the_interview_is_done() -> None:
    assert parse_questions(json.dumps({"questions": []})) == []


def test_a_round_keeps_its_options_recommendation_and_other_box() -> None:
    questions = parse_questions(json.dumps(ROUND))

    assert len(questions) == 2
    first, second = questions
    assert first.options == ["The current team", "A sign-in form", "An empty dashboard"]
    assert first.recommended == 1
    assert first.other_index == 4
    assert second.recommended == 2
    assert second.other_index == 3


@pytest.mark.parametrize(
    "reply",
    [
        {"questions": [{"text": "Which one?", "options": ["First", "Second"], "recommended": 3}]},
        {"questions": [{"text": "Which one?", "options": ["Only one"], "recommended": 1}]},
        {
            "questions": [
                {
                    "text": "Which one?",
                    "options": ["One", "Two", "Three", "Four", "Five"],
                    "recommended": 1,
                }
            ]
        },
        {"questions": [{"text": "Which one?", "options": ["One", "Two"], "recommended": 0}]},
        {"questions": [{"text": "Which one?", "options": ["One", "Two"]}]},
        "not json at all",
    ],
)
def test_an_unusable_round_is_rejected(reply: object) -> None:
    content = reply if isinstance(reply, str) else json.dumps(reply)

    with pytest.raises(LLMResponseError):
        parse_questions(content)
