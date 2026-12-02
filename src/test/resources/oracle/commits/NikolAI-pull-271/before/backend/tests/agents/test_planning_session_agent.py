"""The planning interview agent's reply validation (#246).

The reply is what a model wrote after reading student prose, so only what the model may
decide is validated here: the questions, their options and the recommended one. A reply
that does not fit the schema is a "couldn't plan" result, never a partial round.
"""

# AI contribution: 50%

import json

import pytest

from app.agents.planning_session import parse_questions
from app.providers.errors import LLMResponseError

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
        {"questions": []},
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
        "not json at all",
    ],
)
def test_an_unusable_round_is_rejected(reply: object) -> None:
    content = reply if isinstance(reply, str) else json.dumps(reply)

    with pytest.raises(LLMResponseError):
        parse_questions(content)
