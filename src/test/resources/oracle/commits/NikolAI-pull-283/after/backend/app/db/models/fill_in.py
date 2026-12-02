"""What the dashboard reads about a milestone's user stories and their "Fill in" (#252, #253).

The estimate values come from the story's issue text through ``app.github.story_sections``;
only the latest suggestion and what confirming it wrote are stored.
"""

# AI contribution: 50%

from typing import Literal

from pydantic import BaseModel, ConfigDict

from app.github.project_board import BoardEstimates
from app.github.story_sections import EmptyFields, EstimateValues, StoryEstimates

FillInStatus = Literal["running", "completed", "failed", "interrupted", "writing", "written"]


class FillInView(BaseModel):
    """The latest suggestion for a story: running, ready to confirm, failed with a reason the
    student can read, or written, with the values kept out because their field was filled and
    what reached the Projects boards."""

    model_config = ConfigDict(frozen=True)

    status: FillInStatus
    failure_code: str | None
    failure_reason: str | None
    suggestion: EstimateValues | None
    written: EstimateValues | None
    kept: EstimateValues | None
    # Where the written values went on the Projects boards (#253); None before a write.
    board: BoardEstimates | None = None


class StoryEstimatesView(BaseModel):
    """One user story: its estimates as the issue text holds them, the fields left empty, and
    its latest "Fill in"."""

    model_config = ConfigDict(frozen=True)

    number: int
    title: str
    url: str
    state: Literal["open", "closed"]
    estimates: StoryEstimates
    empty: EmptyFields
    fill_in: FillInView | None


class MilestoneStories(BaseModel):
    """The milestone's user stories, open and closed, in GitHub's order."""

    model_config = ConfigDict(frozen=True)

    stories: list[StoryEstimatesView]
