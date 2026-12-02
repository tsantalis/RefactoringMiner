"""A milestone's burndown (#254, US-24): read-only for everyone who can read the team.

Students, staff and granted stakeholders read the same chart through ``can_read_team``; there
is nothing to write, since the snapshots are recorded by the server each day. Reading only
touches the database, so a slow GitHub never holds the chart up.
"""

# AI contribution: 50%

from typing import Annotated

from fastapi import APIRouter, Depends, Path

from app.api.dependencies import current_user, database
from app.api.planning_access import planning_repository
from app.api.repository_access import Owner, Repo
from app.core.config import Settings, get_settings
from app.db.models.burndown import Burndown
from app.db.models.users import User
from app.db.repositories.burndown_snapshots import list_snapshots
from app.services.burndown import burndown

router = APIRouter(tags=["planning burndown"])

SignedIn = Annotated[User, Depends(current_user)]
AppSettings = Annotated[Settings, Depends(get_settings)]
GitHubNumber = Annotated[int, Path(ge=1, description="GitHub's number, not its id")]


@router.get(
    "/api/repos/{owner}/{repo}/planning/milestones/{milestone_number}/burndown",
    response_model=Burndown,
)
async def read_burndown(
    owner: Owner,
    repo: Repo,
    milestone_number: GitHubNumber,
    user: SignedIn,
    settings: AppSettings,
) -> Burndown:
    """The milestone's open and total story points per day, its scope jumps, the ideal line and
    the stories without points; no days yet before the first daily snapshot."""
    async with database(settings) as connection:
        repository = await planning_repository(connection, owner, repo, user, may_plan=False)
        snapshots = await list_snapshots(connection, repository.id, milestone_number)
    return burndown(milestone_number, snapshots)
