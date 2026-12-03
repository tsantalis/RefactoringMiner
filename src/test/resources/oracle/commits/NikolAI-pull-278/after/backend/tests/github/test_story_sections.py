"""The one reader and writer of a user story's estimate sections in its issue text (#252).

Bodies here are as GitHub's user story issue form writes them (``### <label>`` then the value,
``_No response_`` for a field left empty) or as a student edits them by hand afterwards.
"""

# AI contribution: 50%

import pytest

from app.github.story_sections import (
    EstimateValues,
    TaskEstimate,
    read_estimates,
    write_estimates,
)

FORM_BODY = """### User story

As a student, I want to see my team's ideas, so that we can plan them.

### Acceptance criteria

- [ ] The page lists every open idea

### Tasks (with ideal time)

- [ ] 4.1 List the ideas (3h)
- [x] 4.2 Show who wrote each idea
* [ ] 4.3 Sort the ideas (1.5 hours)

### Story points

5

### Priority

_No response_

### Risk

_No response_

### Unit tests

_No response_
"""


def test_reads_the_values_the_form_holds_and_which_are_empty() -> None:
    estimates = read_estimates(FORM_BODY)

    assert estimates.story_points == "5"
    assert estimates.priority is None
    assert estimates.risk is None
    assert [(task.text, task.ideal_time) for task in estimates.tasks] == [
        ("4.1 List the ideas", "3h"),
        ("4.2 Show who wrote each idea", None),
        ("4.3 Sort the ideas", "1.5 hours"),
    ]


def test_writes_only_into_empty_fields_and_keeps_the_rest_as_written() -> None:
    values = EstimateValues(
        story_points=8,
        priority="High",
        risk="Low",
        tasks=[
            TaskEstimate(text="4.1 List the ideas", ideal_hours=5),
            TaskEstimate(text="4.2 Show who wrote each idea", ideal_hours=2.5),
        ],
    )

    result = write_estimates(FORM_BODY, values)

    assert result.body == FORM_BODY.replace(
        "### Priority\n\n_No response_", "### Priority\n\nHigh"
    ).replace("### Risk\n\n_No response_", "### Risk\n\nLow").replace(
        "- [x] 4.2 Show who wrote each idea\n", "- [x] 4.2 Show who wrote each idea (2.5h)\n"
    )
    assert result.written == EstimateValues(
        priority="High",
        risk="Low",
        tasks=[TaskEstimate(text="4.2 Show who wrote each idea", ideal_hours=2.5)],
    )
    assert result.kept == EstimateValues(
        story_points=8, tasks=[TaskEstimate(text="4.1 List the ideas", ideal_hours=5)]
    )
    assert read_estimates(result.body).priority == "High"


def test_a_missing_section_is_empty_and_is_added_where_the_template_puts_it() -> None:
    body = "## User story\n\nAs a TA, I want a list.\n\n## Risk\nHigh\n\n## Unit tests\n\nNone yet."

    assert read_estimates(body).story_points is None
    result = write_estimates(body, EstimateValues(story_points=3, priority="Low", risk="Low"))

    assert result.body == (
        "## User story\n\nAs a TA, I want a list.\n\n"
        "### Story points\n\n3\n\n### Priority\n\nLow\n\n"
        "## Risk\nHigh\n\n## Unit tests\n\nNone yet."
    )
    assert result.kept == EstimateValues(risk="Low")


def test_a_story_with_no_sections_gets_them_at_the_end() -> None:
    result = write_estimates("As a TA, I want a list.", EstimateValues(story_points=2))

    assert result.body == "As a TA, I want a list.\n\n### Story points\n\n2\n"
    assert write_estimates(None, EstimateValues(risk="Medium")).body == "### Risk\n\nMedium\n"


def test_headings_and_tasks_inside_a_code_fence_are_text_not_fields() -> None:
    body = (
        "### Tasks (with ideal time)\n\n"
        "```\n### Story points\n\n13\n- [ ] Not a task\n```\n"
        "- [ ] Real task\n\n"
        "### Story points\n\n_No response_\n"
    )

    estimates = read_estimates(body)

    assert estimates.story_points is None
    assert [task.text for task in estimates.tasks] == ["Real task"]


def test_a_section_runs_past_its_own_subheadings_and_windows_line_ends_are_kept() -> None:
    body = "### Story points\r\n\r\n#### Why\r\n\r\nWe said 5.\r\n### Risk\r\n\r\n_No response_"

    assert read_estimates(body).story_points == "#### Why\r\n\r\nWe said 5."
    result = write_estimates(body, EstimateValues(story_points=1, risk="High"))

    assert result.body == body.replace("_No response_", "High\r\n")


def test_a_task_with_only_blank_text_is_not_a_task() -> None:
    body = "### Tasks (with ideal time)\n\n- [ ] \u00a0\n- [ ] Real task\n"

    assert [task.text for task in read_estimates(body).tasks] == ["Real task"]


@pytest.mark.parametrize(
    "line",
    [
        "Build (4h) @alice",
        "Build (4h).",
        "Build **(4h)**",
        "Build (~4h)",
        "Build (2-4h)",
        "Build (1h30)",
        "(4h) Build",
        "Build: 4h",
    ],
)
def test_a_time_anywhere_in_the_task_counts_as_filled_and_gets_no_second_one(line: str) -> None:
    body = f"### Tasks (with ideal time)\n\n- [ ] {line}\n"
    [task] = read_estimates(body).tasks

    result = write_estimates(
        body, EstimateValues(tasks=[TaskEstimate(text=task.text, ideal_hours=2)])
    )

    assert task.ideal_time is not None
    assert result.body == body


@pytest.mark.parametrize(
    "line",
    [
        "Add the H2 database for 2FA codes",
        "Render the 3D preview",
        "Add a 2d grid",
        "Show the burndown for the last 14 days",
        "Cache GitHub reads for 5 min",
        "Add 1h timeout to jobs",
        "Cache results for 5m users",
    ],
)
def test_a_number_and_unit_among_the_tasks_words_is_not_its_time(line: str) -> None:
    body = f"### Tasks (with ideal time)\n\n- [ ] {line}\n"

    assert read_estimates(body).tasks[0].ideal_time is None


@pytest.mark.parametrize(
    "story",
    [
        "```inline``` code at the start of a line",
        "```\nexample\n```js\nstill the same example\n```",
    ],
    ids=["inline-span-opens-nothing", "fence-with-info-closes-nothing"],
)
def test_fences_follow_commonmark_so_a_filled_section_stays_filled(story: str) -> None:
    body = f"### User story\n\n{story}\n\n### Risk\n\nLow\n"

    assert read_estimates(body).risk == "Low"
    assert write_estimates(body, EstimateValues(risk="High")).body == body


def test_an_empty_checkbox_and_bullets_under_a_task_are_not_tasks() -> None:
    body = (
        "### Tasks (with ideal time)\n\n"
        "- [ ]\n"
        "- [ ] Build the page\n"
        "  - use the grid\n"
        "  - [ ] check the colours\n"
        "- [x] Test it\n"
    )

    assert [task.text for task in read_estimates(body).tasks] == ["Build the page", "Test it"]


def test_a_list_indented_as_a_whole_still_has_its_tasks() -> None:
    body = "### Tasks (with ideal time)\n\n  - [ ] First\n  - [ ] Second\n"

    assert [task.text for task in read_estimates(body).tasks] == ["First", "Second"]


def test_a_task_named_like_a_timed_one_still_gets_its_time() -> None:
    body = "### Tasks (with ideal time)\n\n- [ ] Write tests (4h)\n- [ ] Write tests\n"
    estimate = TaskEstimate(text="Write tests", ideal_hours=2)

    result = write_estimates(body, EstimateValues(tasks=[estimate]))

    assert read_estimates(body).empty_fields().tasks == ["Write tests"]
    assert result.body == body.replace("- [ ] Write tests\n", "- [ ] Write tests (2h)\n")
    assert result.written.tasks == [estimate]


@pytest.mark.parametrize("heading", ["### Risk:", "### **Risk**", "### **Risk:**", "### _Risk_:"])
def test_a_heading_with_a_colon_or_emphasis_is_still_its_section(heading: str) -> None:
    body = f"### Story points\n\n3\n\n{heading}\n\nLow\n"

    assert read_estimates(body).risk == "Low"
    assert write_estimates(body, EstimateValues(risk="High")).body == body


def test_a_filled_section_wins_over_an_empty_one_with_the_same_title() -> None:
    body = "### Risk\n\n_No response_\n\n### Risk\n\nLow\n"

    assert read_estimates(body).risk == "Low"
    assert write_estimates(body, EstimateValues(risk="High")).body == body
