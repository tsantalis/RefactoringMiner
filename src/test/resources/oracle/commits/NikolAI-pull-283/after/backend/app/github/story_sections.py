"""The one reader and writer of a user story's estimate sections in its issue text (#252, #253).

The course's user story template (``.github/ISSUE_TEMPLATE/user-story.yml``) keeps each field
under its own ``### <label>`` heading, and GitHub's issue form writes ``_No response_`` for a
field left empty. Story points, priority, risk and each task's ideal time are read from those
sections here, and written back here, so every part of NikolAI agrees on what "empty" means;
the burndown (#254) reads story points through the same reader.
A section's text runs to the next heading of the same or a higher level; headings inside code
fences don't count.
"""

# AI contribution: 50%

import re
from collections.abc import Iterator
from typing import Annotated, Final, Literal, NamedTuple

from pydantic import BaseModel, ConfigDict, Field, StringConstraints

from app.agents.planning_tickets import MAX_IDEAL_HOURS, MIN_IDEAL_HOURS

# How GitHub's issue form shows a section left empty.
EMPTY_SECTION: Final = "_No response_"
STORY_POINTS: Final = "Story points"
PRIORITY: Final = "Priority"
RISK: Final = "Risk"
TASKS: Final = "Tasks (with ideal time)"
# The template's sections in its order, so a missing one is written where the form puts it.
TEMPLATE_SECTIONS: Final = (
    "User story",
    "Acceptance criteria",
    TASKS,
    STORY_POINTS,
    PRIORITY,
    RISK,
    "Unit tests",
    "Links",
    "Customer sign-off",
    "GenAI disclosure",
)
# A single-value estimate's field in ``EstimateValues``.
EstimateField = Literal["story_points", "priority", "risk"]
# Each single-value estimate: its field in ``EstimateValues`` and its template section.
ESTIMATE_FIELDS: Final[tuple[tuple[EstimateField, str], ...]] = (
    ("story_points", STORY_POINTS),
    ("priority", PRIORITY),
    ("risk", RISK),
)
MAX_STORY_POINTS: Final = 100
MAX_TASKS: Final = 50
TASK_TEXT_LIMIT: Final = 500

# The template's dropdown options for priority and risk.
Level = Literal["High", "Medium", "Low"]
StoryPoints = Annotated[int, Field(ge=1, le=MAX_STORY_POINTS)]
IdealHours = Annotated[float, Field(ge=MIN_IDEAL_HOURS, le=MAX_IDEAL_HOURS)]

# A story's points as people write them: "5", "5 points", "5 pts", "5 SP".
_POINTS: Final = re.compile(r"(\d+)(?:[ \t]*(?:points?|pts?|sp))?", re.IGNORECASE)
_HEADING: Final = re.compile(r" {0,3}(#{1,6})[ \t]+(.*?)[ \t]*#*[ \t]*")
# A code fence line, as CommonMark reads one: its run of backticks or tildes, then the rest.
_FENCE: Final = re.compile(r" {0,3}(`{3,}|~{3,})(.*)")
# A list item: its indent, then its text after the bullet and any checkbox. "- [ ]" alone has
# no text.
_TASK: Final = re.compile(r"([ \t]*)(?:[-*+]|\d+[.)])[ \t]+(?:\[[ xX]\](?:[ \t]+|$))?(.*?)[ \t]*")
# A list item indented this much more than the list's own items sits under one of them.
_NESTED_INDENT: Final = 2
# A duration as people write one: "4h", "1.5 hours", "~4h", "2-4h", "1h30", "30 min", "2 days".
_DURATION_TEXT: Final = (
    r"~?\d+(?:[.,]\d+)?(?:[ \t]*-[ \t]*\d+(?:[.,]\d+)?)?[ \t]*"
    r"(?:hours?|hrs?|h|minutes?|mins?|m|days?|d)(?:\d+)?"
)
# A task's ideal time, as the template writes it at the end of the line: "(4h)", "(1.5 hours)".
# It is taken off the task's text.
_IDEAL_TIME: Final = re.compile(rf"(.*?)[ \t]*\([ \t]*({_DURATION_TEXT})[ \t]*\)", re.IGNORECASE)
# A time set off from the task's words elsewhere counts as filled too, so no second one is
# written: in parentheses anywhere ("(4h) Build", "**(2-4h)**", "Build (4h) @alice"), or after a
# colon or dash at the end ("Build: 4h"). A number and unit among the words ("Render the 3D
# preview", "for the last 14 days") is part of the task, not its time.
_SET_OFF_TIME: Final = re.compile(
    rf"\([ \t]*({_DURATION_TEXT})[ \t]*\)|[:-][ \t]*({_DURATION_TEXT})[ \t]*$", re.IGNORECASE
)


class TaskLine(BaseModel):
    """One task of the story's task list: its text, and its ideal time when it has one."""

    model_config = ConfigDict(frozen=True)

    text: str
    ideal_time: str | None


class EmptyFields(BaseModel):
    """The estimate fields a suggestion may fill: those left empty, and the text of each task
    with no ideal time."""

    model_config = ConfigDict(frozen=True)

    story_points: bool
    priority: bool
    risk: bool
    tasks: list[str]
    # Whether a task with no ideal time was left out of ``tasks`` because its text is too long to
    # name in a suggestion: the student adds its time on GitHub.
    tasks_too_long: bool = False

    def nothing(self) -> bool:
        """Whether every field already has a value."""
        return not (any(getattr(self, field) for field, _ in ESTIMATE_FIELDS) or self.tasks)


class StoryEstimates(BaseModel):
    """The estimate fields as the issue text holds them; None is a field left empty."""

    model_config = ConfigDict(frozen=True)

    story_points: str | None
    priority: str | None
    risk: str | None
    tasks: list[TaskLine]

    def empty_fields(self) -> EmptyFields:
        """The fields left empty. A task too long to name in a suggestion is left out (and
        flagged), and so are the tasks past ``MAX_TASKS``."""
        untimed = [task.text for task in self.tasks if task.ideal_time is None]
        named = [text for text in untimed if len(text) <= TASK_TEXT_LIMIT]
        return EmptyFields(
            story_points=self.story_points is None,
            priority=self.priority is None,
            risk=self.risk is None,
            tasks=named[:MAX_TASKS],
            tasks_too_long=len(named) < len(untimed),
        )


class TaskEstimate(BaseModel):
    """An ideal time for the task whose text is ``text`` in the story's task list."""

    model_config = ConfigDict(frozen=True)

    text: Annotated[
        str, StringConstraints(strip_whitespace=True, min_length=1, max_length=TASK_TEXT_LIMIT)
    ]
    ideal_hours: IdealHours


class EstimateValues(BaseModel):
    """Values for a story's estimate fields; None, or a task left out, is nothing to write."""

    model_config = ConfigDict(frozen=True)

    story_points: StoryPoints | None = None
    priority: Level | None = None
    risk: Level | None = None
    tasks: list[TaskEstimate] = Field(default_factory=list, max_length=MAX_TASKS)


# A story points, priority or risk value.
SingleValue = int | str


def single_values(values: EstimateValues) -> dict[EstimateField, SingleValue]:
    """The story points, priority and risk that hold a value, in the template's order."""
    found: dict[EstimateField, SingleValue] = {}
    for field, _ in ESTIMATE_FIELDS:
        value = getattr(values, field)
        if value is not None:
            found[field] = value
    return found


class WrittenEstimates(NamedTuple):
    """The new issue text, the values written into it, and those kept out because their field
    already had a value (or their task is no longer in the list)."""

    body: str
    written: EstimateValues
    kept: EstimateValues


def format_hours(hours: float) -> str:
    """An ideal time as the template writes it: ``4h``, ``1.5h``."""
    return f"{hours:g}h"


def section(title: str, text: str) -> str:
    """One template section as the issue form writes it, ready to join with the next one."""
    return f"### {title}\n\n{text}\n\n"


class _Section(NamedTuple):
    """A heading's title and the lines of its text: ``lines[start:end]``."""

    title: str
    heading: int
    start: int
    end: int


def _text_key(text: str) -> str:
    """Text as a key to match on: no case and no extra spaces."""
    return " ".join(text.split()).casefold()


def _title_key(title: str) -> str:
    """A heading's title as a key: also no emphasis or trailing colon, so ``### Risk:`` and
    ``### **Risk**`` are the Risk section too."""
    key = _text_key(title)
    # Twice, for "**Risk:**" (colon inside the emphasis) and "**Risk**:" (outside it).
    for _ in range(2):
        key = key.rstrip(":").strip().strip("*_").strip()
    return key


def _unfenced(lines: list[str], start: int, end: int) -> Iterator[tuple[int, str]]:
    """Each line of ``lines[start:end]`` outside a code fence, with its index and no line end.

    A fence's own opening and closing lines are left out too.
    """
    fence: str | None = None
    for index in range(start, end):
        text = lines[index].rstrip("\r\n")
        if fence is None:
            fence = _opened_fence(text)
            if fence is None:
                yield index, text
        elif _closes(text, fence):
            fence = None


def _opened_fence(text: str) -> str | None:
    """The fence ``text`` opens, or None. As in CommonMark, a backtick fence's info string has
    no backtick, so a line starting with an inline code span opens nothing."""
    found = _FENCE.fullmatch(text)
    if found is None or (found.group(1)[0] == "`" and "`" in found.group(2)):
        return None
    return found.group(1)


def _closes(text: str, fence: str) -> bool:
    """Whether ``text`` closes ``fence``: the same character, at least as many, nothing after."""
    found = _FENCE.fullmatch(text)
    return (
        found is not None
        and found.group(1)[0] == fence[0]
        and len(found.group(1)) >= len(fence)
        and not found.group(2).strip()
    )


def _headings(lines: list[str]) -> list[tuple[int, int, str]]:
    """Each heading outside a code fence: its line, its level and its title."""
    found: list[tuple[int, int, str]] = []
    for index, text in _unfenced(lines, 0, len(lines)):
        heading = _HEADING.fullmatch(text)
        if heading is not None:
            found.append((index, len(heading.group(1)), heading.group(2)))
    return found


def _sections(lines: list[str]) -> dict[str, _Section]:
    """The section of each title, keyed by ``_title_key``: the first one with a value, or the
    first one when none has, so a filled section is never read as empty."""
    headings = _headings(lines)
    sections: dict[str, _Section] = {}
    for position, (index, level, title) in enumerate(headings):
        end = next(
            (line for line, other, _ in headings[position + 1 :] if other <= level), len(lines)
        )
        section = _Section(title, index, index + 1, end)
        key = _title_key(title)
        current = sections.get(key)
        if current is None or (
            _value(lines, current) is None and _value(lines, section) is not None
        ):
            sections[key] = section
    return sections


def _value(lines: list[str], section: _Section | None) -> str | None:
    """A section's text, or None when it is missing, blank or the form's empty marker."""
    if section is None:
        return None
    text = "".join(lines[section.start : section.end]).strip()
    return None if text in ("", EMPTY_SECTION) else text


def _task_lines(lines: list[str], section: _Section | None) -> list[tuple[int, TaskLine]]:
    """The tasks section's list items, outside code fences, each with its line.

    Only the list's own items are tasks: a bullet indented under a task is a note on it.
    """
    if section is None:
        return []
    items: list[tuple[int, int, str]] = []
    for index, text in _unfenced(lines, section.start, section.end):
        item = _TASK.fullmatch(text)
        if item is not None and item.group(2).strip():
            items.append((index, len(item.group(1).expandtabs(4)), item.group(2)))
    if not items:
        return []
    top = min(indent for _, indent, _ in items)
    return [
        (index, _task_line(text)) for index, indent, text in items if indent - top < _NESTED_INDENT
    ]


def _task_line(text: str) -> TaskLine:
    """A task's text and time: a trailing "(4h)" comes off the text; a time elsewhere stays."""
    timed = _IDEAL_TIME.fullmatch(text)
    if timed is not None:
        return TaskLine(text=timed.group(1), ideal_time=timed.group(2))
    found = _SET_OFF_TIME.search(text)
    if found is None:
        return TaskLine(text=text, ideal_time=None)
    return TaskLine(text=text, ideal_time=found.group(1) or found.group(2))


def read_estimates(body: str | None) -> StoryEstimates:
    """Story points, priority, risk and the tasks as the issue text holds them now."""
    lines = (body or "").splitlines(keepends=True)
    sections = _sections(lines)
    return StoryEstimates(
        story_points=_value(lines, sections.get(_title_key(STORY_POINTS))),
        priority=_value(lines, sections.get(_title_key(PRIORITY))),
        risk=_value(lines, sections.get(_title_key(RISK))),
        tasks=[task for _, task in _task_lines(lines, sections.get(_title_key(TASKS)))],
    )


def read_story_points(body: str | None) -> int | None:
    """The story's points as a number (the burndown, #254): the "Story points" section's first
    line when it is a whole number from 1 to ``MAX_STORY_POINTS``, alone or followed by a unit
    ("5", "5 points", "5 pts", "5 SP"). Anything else counts as a story without points."""
    value = read_estimates(body).story_points
    found = None if value is None else _POINTS.fullmatch(value.splitlines()[0].strip())
    if found is None:
        return None
    points = int(found.group(1))
    return points if 1 <= points <= MAX_STORY_POINTS else None


def _line_end(line: str) -> str:
    return line[len(line.rstrip("\r\n")) :]


def _write_tasks(
    lines: list[str], estimates: list[TaskEstimate]
) -> tuple[list[TaskEstimate], list[TaskEstimate]]:
    """Add each estimate's time to the first line of its task that has none yet, in place.

    Returns the estimates written and those kept out: their task has a time, or is gone.
    """
    tasks = _task_lines(lines, _sections(lines).get(_title_key(TASKS)))
    used: set[int] = set()
    written: list[TaskEstimate] = []
    kept: list[TaskEstimate] = []
    for estimate in estimates:
        wanted = _text_key(estimate.text)
        index = next(
            (
                index
                for index, task in tasks
                if index not in used and task.ideal_time is None and _text_key(task.text) == wanted
            ),
            None,
        )
        if index is None:
            kept.append(estimate)
            continue
        used.add(index)
        line = lines[index]
        timed = f" ({format_hours(estimate.ideal_hours)})"
        lines[index] = line.rstrip("\r\n").rstrip() + timed + _line_end(line)
        written.append(estimate)
    return written, kept


def _insert_at(sections: dict[str, _Section], title: str, line_count: int) -> int:
    """Where a missing section goes: before the first later template section, or at the end."""
    later = TEMPLATE_SECTIONS[TEMPLATE_SECTIONS.index(title) + 1 :]
    for name in later:
        section = sections.get(_title_key(name))
        if section is not None:
            return section.heading
    return line_count


def _fill(lines: list[str], title: str, text: str, newline: str) -> list[str]:
    """``lines`` with ``text`` as the section's value, adding the section where it is missing."""
    sections = _sections(lines)
    section = sections.get(_title_key(title))
    if section is not None:
        if not _line_end(lines[section.heading]):
            lines[section.heading] += newline
        gap = [newline] if section.end < len(lines) else []
        return [*lines[: section.start], newline, text + newline, *gap, *lines[section.end :]]
    at = _insert_at(sections, title, len(lines))
    added = [f"### {title}{newline}", newline, text + newline]
    if at < len(lines):
        return [*lines[:at], *added, newline, *lines[at:]]
    if lines and not _line_end(lines[-1]):
        lines[-1] += newline
    lead = [newline] if lines and lines[-1].strip() else []
    return [*lines, *lead, *added]


def write_estimates(body: str | None, values: EstimateValues) -> WrittenEstimates:
    """``body`` with each value written into its field, only where that field is empty now.

    A field that has a value is never changed, so callers pass the issue text as GitHub has it
    just before writing. A task's time goes at the end of its line, as the template shows it.
    """
    text = body or ""
    newline = "\r\n" if "\r\n" in text else "\n"
    lines = text.splitlines(keepends=True)
    tasks_written, tasks_kept = _write_tasks(lines, values.tasks)
    written: dict[str, object] = {}
    kept: dict[str, object] = {}
    for field, title in ESTIMATE_FIELDS:
        value = getattr(values, field)
        if value is None:
            continue
        if _value(lines, _sections(lines).get(_title_key(title))) is not None:
            kept[field] = value
            continue
        lines = _fill(lines, title, str(value), newline)
        written[field] = value
    return WrittenEstimates(
        body="".join(lines),
        written=EstimateValues.model_validate({**written, "tasks": tasks_written}),
        kept=EstimateValues.model_validate({**kept, "tasks": tasks_kept}),
    )
