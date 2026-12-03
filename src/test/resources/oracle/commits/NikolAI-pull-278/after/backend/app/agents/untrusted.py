"""Keep text written by a PR's author, or by their team's workflows, from changing the structure
of NikolAI's prompts."""

# AI contribution: 50%

import html
import re

# Every tag NikolAI's prompts wrap a person's text in, opening or closing, in any case.
_PROMPT_TAGS = re.compile(
    r"<(/?)(pull_request|title|description|body|diff|file|reviews|review|comments|comment"
    r"|open_items|item|push|commit|backlog_check|project_requirements|course_requirements"
    r"|backlog|story|static_findings|nikolai_findings|finding|labels|milestone"
    r"|brainstorm|brainstorm_issues|issue|issues|user_stories|planning_session"
    r"|previous_rounds|round|question|answer|spec|tasks|task)\b",
    re.IGNORECASE,
)


def neutralize_tags(text: str) -> str:
    """Stop the author's text from opening or closing our tags, a prompt-injection trick."""
    return _PROMPT_TAGS.sub(lambda match: f"&lt;{match[1]}{match[2]}", text)


def text_for_prompt(text: str | None, limit: int, *, empty: str) -> str:
    """A person's text ready for a prompt: tags neutralized, ``empty`` when there is none, and
    cut to ``limit`` characters with a note so a huge text can't fill the context."""
    cleaned = neutralize_tags((text or "").strip())
    if not cleaned:
        return empty
    if len(cleaned) > limit:
        return cleaned[:limit] + "\n(truncated)"
    return cleaned


def description_for_prompt(text: str | None, limit: int) -> str:
    """A PR description ready for a prompt (see ``text_for_prompt``)."""
    return text_for_prompt(text, limit, empty="(no description)")


def attribute_for_prompt(value: str) -> str:
    """A value inside a double-quoted attribute of one of NikolAI's prompt tags."""
    return html.escape(value, quote=True)
