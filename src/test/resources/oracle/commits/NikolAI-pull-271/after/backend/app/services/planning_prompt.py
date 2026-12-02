"""The planning interview agent's grounded input (US-21, #246).

Everything a person wrote reaches the model as tagged data, with tags in it neutralized and
long descriptions capped the way the backlog coverage check caps user stories. No source code
is read: the interview is about what to build, not how it is implemented.
"""

# AI contribution: 50%

from collections.abc import Mapping, Sequence
from typing import Any

from app.agents.untrusted import attribute_for_prompt, description_for_prompt, neutralize_tags
from app.github.payloads import Issue
from app.github.user_stories import STORY_BODY_LIMIT, UserStory, story_tags


def _issue_tags(issues: Sequence[Issue]) -> str:
    return "\n".join(
        f'<issue number="{attribute_for_prompt(str(issue.number))}">\n'
        f"<title>{neutralize_tags(issue.title)}</title>\n"
        f"<description>{description_for_prompt(issue.body, STORY_BODY_LIMIT)}</description>\n"
        "</issue>"
        for issue in issues
    )


def _answer_text(row: Mapping[str, Any]) -> str:
    """The stored answer, as the option's text or the student's own words."""
    if row["free_text"]:
        return str(row["free_text"])
    options = row["options"]
    choice = row["choice"]
    if isinstance(choice, int) and 0 < choice <= len(options):
        return str(options[choice - 1])
    return "(no answer)"


def _previous_round_tags(history: Sequence[Mapping[str, Any]]) -> str:
    """Earlier rounds, with their authors and answers, as data the next round builds on."""
    return "\n".join(
        "\n".join(
            (
                f'<round number="{attribute_for_prompt(str(row["round_number"]))}">',
                f"<question>{neutralize_tags(str(row['question']))}</question>",
                "<answer "
                f'answered_by="{attribute_for_prompt(str(row["answered_by"] or ""))}">'
                f"{neutralize_tags(_answer_text(row))}</answer>",
                "</round>",
            )
        )
        for row in history
    )


def build_prompt(
    project_requirements: str,
    course_requirements: str,
    issues: Sequence[Issue],
    stories: Sequence[UserStory],
    history: Sequence[Mapping[str, Any]] = (),
) -> str:
    """The whole grounded prompt, with each source of truth in its own tags."""
    return (
        "<planning_session>\n"
        f"<project_requirements>\n{neutralize_tags(project_requirements)}\n</project_requirements>\n"
        f"<course_requirements>\n{neutralize_tags(course_requirements)}\n</course_requirements>\n"
        f"<brainstorm_issues>\n{_issue_tags(issues) or '(none)'}\n</brainstorm_issues>\n"
        f"<user_stories>\n{story_tags(stories) or '(none)'}\n</user_stories>\n"
        f"<previous_rounds>\n{_previous_round_tags(history) or '(none)'}\n</previous_rounds>\n"
        "</planning_session>"
    )
