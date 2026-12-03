"""Read a repository's ``user story`` issues from GitHub (US-13.2, US-12.2).

The label rule lives here, and so does the read of one issue: everything that talks to
GitHub about a user story belongs in ``app/github``, not in a service.
"""

# AI contribution: 50%

from collections.abc import Iterable, Sequence
from typing import Final, Literal, NamedTuple

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from githubkit.utils import UNSET
from pydantic import BaseModel, TypeAdapter

from app.agents.untrusted import attribute_for_prompt, description_for_prompt, neutralize_tags
from app.core.config import Settings
from app.github.client import repository_client
from app.github.payloads import Issue

USER_STORY_LABEL: Final = "user story"  # The label .github/ISSUE_TEMPLATE/user-story.yml sets.


def has_user_story_label(names: Iterable[str]) -> bool:
    """Whether any label is the course's user story label (matched without case)."""
    return any(name.casefold() == USER_STORY_LABEL.casefold() for name in names)


def is_user_story_issue(issue: Issue) -> bool:
    """Whether the issue carries the course's user story label."""
    return has_user_story_label(label.name for label in issue.labels)


async def read_issue(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str, number: int
) -> Issue:
    """One issue from an open GitHub client, validated into the fields NikolAI reads.

    Raises:
        GitHubException: GitHub refused or failed the read.
        ValidationError: GitHub's answer lacks the fields a check needs.
    """
    response = await github.rest.issues.async_get(owner=owner, repo=repo, issue_number=number)
    return Issue.model_validate(response.json())


async def read_issue_now(settings: Settings, full_name: str, number: int) -> Issue:
    """The current issue of a repository, from a short-lived client.

    Raises:
        ConfigurationError: the GitHub App isn't configured.
        GitHubException: GitHub refused or failed the read.
        ValidationError: GitHub's answer lacks the fields a check needs.
    """
    owner, repo = full_name.split("/", 1)
    github = await repository_client(settings, owner, repo)
    async with github:
        return await read_issue(github, owner, repo, number)


# Past this, the prompt would no longer fit a model's context, and a backlog cut short would
# report requirements as uncovered when a story left out covers them.
MAX_USER_STORIES: Final = 200
# One description longer than this would fill the context and crowd out the other stories.
STORY_BODY_LIMIT: Final = 2_000
_PAGE_SIZE: Final = 100


class UserStory(NamedTuple):
    number: int
    title: str
    body: str
    url: str
    state: Literal["open", "closed"]


def story_tags(stories: Sequence[UserStory]) -> str:
    """The stories as one tagged block: people's text stays data, never prompt instructions."""
    return "\n".join(
        f'<story number="{attribute_for_prompt(str(story.number))}" state="{story.state}">\n'
        f"<title>{neutralize_tags(story.title)}</title>\n"
        f"<description>{description_for_prompt(story.body, STORY_BODY_LIMIT)}</description>\n"
        "</story>"
        for story in stories[:MAX_USER_STORIES]
    )


class _ListedIssue(BaseModel):
    """The fields NikolAI reads from GitHub's issue list.

    Not githubkit's ``parsed_data``: its schema rejects fields GitHub has added since, such as a
    label's ``archived_by``, which would fail every check on a repository with such a label.
    """

    number: int
    title: str
    body: str | None = None
    html_url: str
    state: Literal["open", "closed"]
    pull_request: object | None = None


_LISTED_ISSUES: Final = TypeAdapter(list[_ListedIssue])


class TooManyUserStoriesError(Exception):
    """The repository has more than ``MAX_USER_STORIES`` user stories."""


async def list_user_stories(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    *,
    milestone_number: int | None = None,
) -> list[UserStory]:
    """Every open and closed user story of the repository, or of one milestone, in GitHub's
    order.

    Raises:
        TooManyUserStoriesError: past ``MAX_USER_STORIES``.
        githubkit.exception.GitHubException: GitHub refused or didn't answer.
    """
    stories: list[UserStory] = []
    page = 1
    # Left out, GitHub lists every issue; "*" would list only those on some milestone.
    milestone = UNSET if milestone_number is None else str(milestone_number)
    while True:
        response = await github.rest.issues.async_list_for_repo(
            owner=owner,
            repo=repo,
            milestone=milestone,
            state="all",
            labels=USER_STORY_LABEL,
            per_page=_PAGE_SIZE,
            page=page,
        )
        issues = _LISTED_ISSUES.validate_python(response.json())
        stories += [
            UserStory(issue.number, issue.title, issue.body or "", issue.html_url, issue.state)
            for issue in issues
            if issue.pull_request is None  # GitHub lists pull requests as issues too.
        ]
        if len(stories) > MAX_USER_STORIES:
            raise TooManyUserStoriesError
        if len(issues) < _PAGE_SIZE:
            return stories
        page += 1
