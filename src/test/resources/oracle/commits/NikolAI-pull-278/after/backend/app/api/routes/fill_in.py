"""A milestone's user stories, and "Fill in" for their empty estimates (#252, US-23).

The same access rules as the other planning routes: a session (401), an allowed ``Origin`` for
writes (403), and only the team's students may ask for a suggestion or confirm one; staff read
the list. GitHub and the model are called outside the short request connection, and GitHub is
written to only when a student confirms.
"""

# AI contribution: 50%

from typing import Annotated

from fastapi import APIRouter, Depends, Path

from app.api.dependencies import (
    current_user,
    database,
    get_llm_provider,
    require_allowed_origin,
)
from app.api.planning_access import planning_http_error, planning_repository
from app.api.repository_access import Owner, Repo
from app.core.config import Settings, get_settings
from app.db.models.fill_in import MilestoneStories, StoryEstimatesView
from app.db.models.users import User
from app.github.story_sections import EstimateValues
from app.providers.base import LLMProvider
from app.services.fill_in import confirm_fill_in, fill_in_story, milestone_stories
from app.services.planning_rounds import PlanningError

router = APIRouter(tags=["planning fill in"])

SignedIn = Annotated[User, Depends(current_user)]
AppSettings = Annotated[Settings, Depends(get_settings)]
Provider = Annotated[LLMProvider | None, Depends(get_llm_provider)]
GitHubNumber = Annotated[int, Path(ge=1, description="GitHub's number, not its id")]


@router.get(
    "/api/repos/{owner}/{repo}/planning/milestones/{milestone_number}/stories",
    response_model=MilestoneStories,
)
async def list_milestone_stories(
    owner: Owner,
    repo: Repo,
    milestone_number: GitHubNumber,
    user: SignedIn,
    settings: AppSettings,
) -> MilestoneStories:
    """The milestone's user stories, their estimates, the fields left empty and each one's
    latest suggestion."""
    try:
        async with database(settings) as connection:
            repository = await planning_repository(connection, owner, repo, user, may_plan=False)
        return await milestone_stories(settings, repository, milestone_number)
    except PlanningError as error:
        raise planning_http_error(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/stories/{issue_number}/fill-in",
    dependencies=[Depends(require_allowed_origin)],
    response_model=StoryEstimatesView,
)
async def fill_in_story_estimates(
    owner: Owner,
    repo: Repo,
    issue_number: GitHubNumber,
    user: SignedIn,
    settings: AppSettings,
    provider: Provider,
) -> StoryEstimatesView:
    """Suggest values for the story's empty fields; nothing is written to GitHub yet."""
    try:
        async with database(settings) as connection:
            repository = await planning_repository(connection, owner, repo, user, may_plan=True)
        return await fill_in_story(settings, repository, user, issue_number, provider)
    except PlanningError as error:
        raise planning_http_error(error) from error


@router.post(
    "/api/repos/{owner}/{repo}/planning/stories/{issue_number}/fill-in/confirm",
    dependencies=[Depends(require_allowed_origin)],
    response_model=StoryEstimatesView,
)
async def confirm_story_estimates(
    owner: Owner,
    repo: Repo,
    issue_number: GitHubNumber,
    values: EstimateValues,
    user: SignedIn,
    settings: AppSettings,
) -> StoryEstimatesView:
    """Write the values the student confirmed into the story's issue text, only into fields
    that are still empty; a value left out (null) isn't written."""
    try:
        async with database(settings) as connection:
            repository = await planning_repository(connection, owner, repo, user, may_plan=True)
        return await confirm_fill_in(settings, repository, user, issue_number, values)
    except PlanningError as error:
        raise planning_http_error(error) from error
