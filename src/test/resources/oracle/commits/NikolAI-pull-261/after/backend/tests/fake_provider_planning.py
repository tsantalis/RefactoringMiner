"""The planning-interview branch of the fake LLM provider (#246).

``FakeProvider`` recognises the planning agent by its system prompt and delegates its reply here,
so the reply, its error and its gate live together. The gate lets a test hold a round's model call
until it decides, which makes a double submit deterministic.
"""

# AI contribution: 50%

import asyncio
import json
from collections.abc import Callable, Sequence
from typing import Final

from app.agents.planning_session import SYSTEM_PROMPT as PLANNING_SESSION_PROMPT
from app.providers.base import ChatMessage, Completion
from app.providers.errors import LLMError

# A usable first round, so a start test need not script a reply just to get one.
DEFAULT_REPLY: Final = json.dumps(
    {
        "questions": [
            {
                "text": "What should the first screen show?",
                "options": ["The current team", "A sign-in form"],
                "recommended": 1,
            }
        ]
    }
)


class FakePlanningProvider:
    """Planning-interview state and routing, mixed into ``FakeProvider``."""

    error: Exception | None
    planning_session: Completion

    def init_planning(
        self,
        planning_session: Completion,
        planning_session_error: LLMError | None,
    ) -> None:
        """Set the reply and error the planning agent will get; called by ``FakeProvider``."""
        self.planning_session = planning_session
        self.planning_session_error = planning_session_error
        self.planning_session_calls: list[list[ChatMessage]] = []
        self.planning_session_gate: asyncio.Event | None = None

    async def planning_completion(
        self, messages: Sequence[ChatMessage], fallback: Callable[[], Completion]
    ) -> Completion:
        """Answer the planning agent's call, or use the caller's fallback for another agent."""
        if messages[0].content != PLANNING_SESSION_PROMPT:
            return fallback()
        self.planning_session_calls.append(list(messages))
        if self.error is not None:
            raise self.error
        if self.planning_session_error is not None:
            raise self.planning_session_error
        if self.planning_session_gate is not None:
            await self.planning_session_gate.wait()
        return self.planning_session
