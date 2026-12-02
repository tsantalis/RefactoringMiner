"""A milestone's burndown (#254, US-24): what a daily snapshot records and what the dashboard
reads.

Story points come from each story's issue text through ``app.github.story_sections``; a
snapshot keeps the totals, each story's points and the stories without points.
"""

# AI contribution: 50%

import datetime as dt
from typing import Literal

from pydantic import BaseModel, ConfigDict


class UnpointedStory(BaseModel):
    """A user story whose "Story points" section holds no whole number of points."""

    model_config = ConfigDict(frozen=True)

    number: int
    title: str
    url: str
    state: Literal["open", "closed"]


class MilestoneSnapshot(BaseModel):
    """One open milestone's stories on one day. ``starts_at`` and ``due_at`` are None together,
    when the milestone has no due date."""

    model_config = ConfigDict(frozen=True)

    milestone_number: int
    milestone_title: str
    starts_at: dt.datetime | None
    due_at: dt.datetime | None
    open_points: int
    total_points: int
    # Each story on the milestone, by issue number: its points, or None without any.
    story_points: dict[int, int | None]
    unpointed: list[UnpointedStory]


class BurndownDay(BaseModel):
    """The open and total points on one day, and the scope added since the day before: the
    stories that weren't on the milestone then, and their points. A story re-estimated or
    removed is not a scope jump."""

    model_config = ConfigDict(frozen=True)

    date: dt.date
    open_points: int
    total_points: int
    added_points: int
    added_stories: list[int]


class IdealLine(BaseModel):
    """From the milestone's start (the previous milestone's due date, or its creation date for
    the first one) at the first snapshot's total points, down to zero on its due date."""

    model_config = ConfigDict(frozen=True)

    start: dt.date
    due: dt.date
    points: int


class Burndown(BaseModel):
    """A milestone's burndown, one day per snapshot; no days before the first snapshot."""

    model_config = ConfigDict(frozen=True)

    milestone_number: int
    milestone_title: str | None
    days: list[BurndownDay]
    ideal: IdealLine | None
    unpointed: list[UnpointedStory]
