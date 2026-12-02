"""The Story review view's API (US-12.2): the latest result, its state, and Re-check.

The review keeps the extension's existing ``storyReview`` shape. A sibling status endpoint
says whether a check is missing, running, completed or failed, so the view can show those
states without changing that shape. Like every repository route, a request needs a session
(401) and passes ``readable_repository`` before any team data is read: 404
``repository_not_registered`` for an unknown repository, 403 without access.
"""

# AI contribution: 50%

import logging
from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Path, status
from githubkit.exception import GitHubException, RequestFailed
from pydantic import ValidationError

from app.api.dependencies import current_user, database, get_llm_provider, require_allowed_origin
from app.api.repository_access import Owner, Repo, not_found, readable_repository
from app.core.config import ConfigurationError, Settings, get_settings
from app.db.models.story_review import StoryReview, StoryReviewState
from app.db.models.team_overview import Viewer
from app.db.models.users import User
from app.db.repositories.feedback import RegisteredRepository
from app.db.repositories.issues import (
    find_story_issue,
    issue_is_user_story,
    stored_issue,
    upsert_issue,
)
from app.db.repositories.story_checks import (
    StoredStoryReview,
    latest_story_review,
    latest_story_review_state,
)
from app.github.payloads import Issue
from app.github.user_stories import is_user_story_issue, read_issue_now
from app.providers.base import LLMProvider
from app.services.story_check import recheck_story
from app.services.viewers import team_viewer

logger = logging.getLogger(__name__)
router = APIRouter(
    prefix="/api/repos/{owner}/{repo}/issues/{number}/story-review",
    tags=["story review"],
)

SignedIn = Annotated[User, Depends(current_user)]
AppSettings = Annotated[Settings, Depends(get_settings)]
IssueNumber = Annotated[int, Path(ge=1)]


async def _story_access(
    settings: Settings,
    owner: str,
    repo: str,
    number: int,
    user: User,
) -> tuple[RegisteredRepository, UUID, Viewer]:
    """The readable repository, the story's ID and the viewer, or the access rule's error."""
    async with database(settings) as connection:
        repository = await readable_repository(connection, owner, repo, user)
        issue_id = await find_story_issue(connection, repository.id, number)
        if issue_id is not None:
            if not await issue_is_user_story(connection, issue_id):
                raise not_found("story_review_not_found")
            _, viewer = await team_viewer(connection, repository, user)
            return repository, issue_id, viewer
    # NikolAI has never seen this issue: read it from GitHub and remember it, so a story
    # written before the App was installed on the repository can be seen and re-checked.
    return await _remember_story(settings, repository, number, user)


async def _remember_story(
    settings: Settings, repository: RegisteredRepository, number: int, user: User
) -> tuple[RegisteredRepository, UUID, Viewer]:
    """The story NikolAI never stored: read it from GitHub, store it, and answer with it.

    Only a user story's row is written: an issue that is not one stays a 404, and
    nothing about it is remembered.
    """
    issue = await _read_issue(settings, repository, number)
    if not is_user_story_issue(issue):
        raise not_found("story_review_not_found")
    async with database(settings) as connection:
        issue_id = await upsert_issue(connection, repository.id, stored_issue(issue))
        _, viewer = await team_viewer(connection, repository, user)
    return repository, issue_id, viewer


async def _read_issue(settings: Settings, repository: RegisteredRepository, number: int) -> Issue:
    """The issue from GitHub, or the error that says why it could not be read.

    Raises:
        HTTPException: 404 when GitHub has no such issue, 503 when GitHub could not answer.
    """
    try:
        return await read_issue_now(settings, repository.full_name, number)
    except (ConfigurationError, GitHubException, ValidationError) as error:
        logger.error("Could not read %s#%s: %s", repository.full_name, number, type(error).__name__)
        if isinstance(error, RequestFailed) and error.response.status_code == 404:
            raise not_found("story_review_not_found") from None
        raise HTTPException(
            status.HTTP_503_SERVICE_UNAVAILABLE,
            detail={"code": "github_unavailable"},
        ) from None


def _state(viewer: Viewer, stored: StoredStoryReview) -> StoryReviewState:
    """The API's state response, with the viewer the stored row doesn't know."""
    return StoryReviewState(
        viewer=viewer,
        status=stored.status,
        reason=stored.reason,
        checked_at=stored.checked_at,
    )


@router.get("")
async def get_story_review(
    owner: Owner,
    repo: Repo,
    number: IssueNumber,
    user: SignedIn,
    settings: AppSettings,
) -> StoryReview:
    """The story's latest completed check, in the existing review shape."""
    _, issue_id, viewer = await _story_access(settings, owner, repo, number, user)
    async with database(settings) as connection:
        stored = await latest_story_review(connection, issue_id)
    if stored is None:
        raise not_found("story_review_not_found")
    return StoryReview(viewer=viewer, checked_at=stored.checked_at, **stored.review.model_dump())


@router.get("/status")
async def get_story_review_status(
    owner: Owner,
    repo: Repo,
    number: IssueNumber,
    user: SignedIn,
    settings: AppSettings,
) -> StoryReviewState:
    """Whether the story has no check yet, one running, or its latest finished result."""
    _, issue_id, viewer = await _story_access(settings, owner, repo, number, user)
    async with database(settings) as connection:
        stored = await latest_story_review_state(
            connection, issue_id, settings.story_check_stale_minutes
        )
    return _state(viewer, stored)


@router.post("", dependencies=[Depends(require_allowed_origin)])
async def recheck_story_review(
    owner: Owner,
    repo: Repo,
    number: IssueNumber,
    user: SignedIn,
    settings: AppSettings,
    provider: Annotated[LLMProvider | None, Depends(get_llm_provider)],
) -> StoryReviewState:
    """Run a new check, or return the running one instead of starting a second.

    The check runs inside the request: it is one model call, and the answer says what
    the story's state is afterwards. A check that is already running is not started a
    second time: the running one is answered instead.
    """
    repository, issue_id, viewer = await _story_access(settings, owner, repo, number, user)
    async with database(settings) as connection:
        stored = await latest_story_review_state(
            connection, issue_id, settings.story_check_stale_minutes
        )
    if stored.status == "running":
        return _state(viewer, stored)

    await recheck_story(repository, issue_id, number, provider, settings)

    async with database(settings) as connection:
        stored = await latest_story_review_state(
            connection, issue_id, settings.story_check_stale_minutes
        )
    return _state(viewer, stored)
