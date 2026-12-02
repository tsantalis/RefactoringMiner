"""The planning interview agent's grounded input (US-21, #246).

Everything a person wrote reaches the model as tagged data, with tags in it neutralized and
long descriptions capped the way the backlog coverage check caps user stories. No source code
is read: the interview is about what to build, not how it is implemented.
"""

# AI contribution: 50%

from collections.abc import Sequence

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


def build_prompt(
    project_requirements: str,
    course_requirements: str,
    issues: Sequence[Issue],
    stories: Sequence[UserStory],
) -> str:
    """The whole grounded prompt, with each source of truth in its own tags."""
    return (
        "<planning_session>\n"
        f"<project_requirements>\n{neutralize_tags(project_requirements)}\n</project_requirements>\n"
        f"<course_requirements>\n{neutralize_tags(course_requirements)}\n</course_requirements>\n"
        f"<brainstorm_issues>\n{_issue_tags(issues) or '(none)'}\n</brainstorm_issues>\n"
        f"<user_stories>\n{story_tags(stories) or '(none)'}\n</user_stories>\n"
        "</planning_session>"
    )
