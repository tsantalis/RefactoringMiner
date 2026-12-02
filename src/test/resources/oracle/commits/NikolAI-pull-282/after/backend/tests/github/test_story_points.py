"""A story's points as the burndown counts them (#254), read through the template reader of #252.

Bodies are as GitHub's user story issue form writes them, or as a student edits them by hand.
"""

# AI contribution: 50%

import pytest

from app.github.story_sections import read_story_points


@pytest.mark.parametrize(
    ("value", "points"),
    [("5", 5), ("8 points", 8), ("3 pts", 3), ("13 SP", 13), ("1 point\n\nA rough guess", 1)],
)
def test_reads_the_number_the_story_points_section_holds(value: str, points: int) -> None:
    body = f"### User story\n\nAs a student...\n\n### Story points\n\n{value}\n\n### Risk\n\nLow\n"

    assert read_story_points(body) == points


@pytest.mark.parametrize("value", ["_No response_", "three", "3.5", "0", "101", "about 5", "5-8"])
def test_anything_but_a_whole_number_of_points_is_a_story_without_points(value: str) -> None:
    body = f"### Story points\n\n{value}\n"

    assert read_story_points(body) is None


@pytest.mark.parametrize("body", [None, "", "As a student, I want a list."])
def test_a_story_with_no_story_points_section_has_no_points(body: str | None) -> None:
    assert read_story_points(body) is None
