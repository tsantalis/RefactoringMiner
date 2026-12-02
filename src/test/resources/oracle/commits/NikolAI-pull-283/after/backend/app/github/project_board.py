"""A user story's estimates on the Projects boards it is on, through GitHub's GraphQL API (#253).

ADR 0004: confirmed estimates also go to the board where the App can reach it, which takes the
"Projects" permission. The boards are the ones the story's issue is already on; a board the App
can't see is left out of GitHub's answer, or refused with ``FORBIDDEN``, and its values are
copied by hand. On each board, the field named like the template section ("Story points",
"Priority", "Risk", case and spacing ignored) gets the value, only when it is empty there.
Task ideal times stay in the issue text: they belong to tasks, not to the story's board item.
"""

# AI contribution: 50%

import logging
from typing import Any, Final, Literal, NamedTuple

from githubkit import GitHub
from githubkit.auth import AppInstallationAuthStrategy
from githubkit.exception import GitHubException, GraphQLFailed
from pydantic import BaseModel, ConfigDict, Field

from app.github.story_sections import (
    ESTIMATE_FIELDS,
    EstimateField,
    EstimateValues,
    SingleValue,
    single_values,
)

logger = logging.getLogger(__name__)

# The values to set on a board, by field.
_Wanted = dict[EstimateField, SingleValue]

BoardReason = Literal["not_on_board", "no_board", "fields_missing", "failed"]
# The GraphQL error that only hides a board the App has no access to.
_HIDDEN_BOARD: Final = "FORBIDDEN"
# GraphQL needs page sizes. A story is on a few boards with a dozen fields each; a field past
# these is treated as missing, so its value is shown to copy instead.
_BOARDS_READ: Final = 20
_FIELDS_READ: Final = 50

_ITEMS_QUERY: Final = f"""
query($owner: String!, $repo: String!, $number: Int!) {{
  repository(owner: $owner, name: $repo) {{
    issue(number: $number) {{
      projectItems(first: {_BOARDS_READ}, includeArchived: false) {{
        nodes {{
          id
          project {{
            id title url
            fields(first: {_FIELDS_READ}) {{
              nodes {{
                ... on ProjectV2FieldCommon {{ id name dataType }}
                ... on ProjectV2SingleSelectField {{ options {{ id name }} }}
              }}
            }}
          }}
          fieldValues(first: {_FIELDS_READ}) {{
            nodes {{
              ... on ProjectV2ItemFieldValueCommon {{
                field {{ ... on ProjectV2FieldCommon {{ name }} }}
              }}
            }}
          }}
        }}
      }}
    }}
  }}
}}
"""

_UPDATE_MUTATION: Final = """
mutation($project: ID!, $item: ID!, $field: ID!, $value: ProjectV2FieldValue!) {
  updateProjectV2ItemFieldValue(
    input: {projectId: $project, itemId: $item, fieldId: $field, value: $value}
  ) { projectV2Item { id } }
}
"""


class BoardOutcome(BaseModel):
    """One board the story is on: the fields set there, and those kept as the board had them."""

    model_config = ConfigDict(frozen=True)

    title: str
    url: str
    written: list[EstimateField]
    kept: list[EstimateField]


class BoardEstimates(BaseModel):
    """What reached the boards, and the values a student copies onto a board by hand, with why:
    the story is on no board, it is on a board NikolAI can't reach, a board has no field for a
    value, or GitHub refused to set one."""

    model_config = ConfigDict(frozen=True)

    boards: list[BoardOutcome]
    to_copy: EstimateValues
    reason: BoardReason | None


class _Named(BaseModel):
    name: str | None = None


class _Option(BaseModel):
    id: str
    name: str


class _Field(BaseModel):
    id: str | None = None
    name: str | None = None
    dataType: str | None = None  # noqa: N815 (GitHub's name)
    options: list[_Option] = Field(default_factory=list)


class _Fields(BaseModel):
    nodes: list[_Field | None]


class _Project(BaseModel):
    id: str
    title: str
    url: str
    fields: _Fields


class _Value(BaseModel):
    field: _Named | None = None


class _Values(BaseModel):
    nodes: list[_Value | None]


class _Item(BaseModel):
    id: str
    project: _Project
    fieldValues: _Values  # noqa: N815 (GitHub's name)


class _FieldResult(NamedTuple):
    """Where each wanted value went on one board."""

    written: list[EstimateField]
    kept: list[EstimateField]
    missing: list[EstimateField]
    failed: list[EstimateField]


def _key(name: str | None) -> str:
    return " ".join((name or "").split()).casefold()


def _field_value(board_field: _Field, value: SingleValue) -> dict[str, Any] | None:
    """The GraphQL value that sets ``board_field`` to ``value``, or None if it can't hold it."""
    if board_field.dataType == "SINGLE_SELECT":
        option = next((o for o in board_field.options if _key(o.name) == _key(str(value))), None)
        return None if option is None else {"singleSelectOptionId": option.id}
    if board_field.dataType == "NUMBER" and isinstance(value, int):
        return {"number": value}
    if board_field.dataType == "TEXT":
        return {"text": str(value)}
    return None


class _Boards(NamedTuple):
    """The story's items on the boards the App can see, and whether GitHub hid another one."""

    items: list[_Item]
    hidden: bool

    @property
    def reached_all(self) -> bool:
        """Whether the story is on a board and NikolAI can see every board it is on."""
        return bool(self.items) and not self.hidden


async def _board_items(
    github: GitHub[AppInstallationAuthStrategy], owner: str, repo: str, number: int
) -> _Boards:
    """The story's items on the boards the App can see; a board it can't see is left out.

    Raises:
        githubkit.exception.GitHubException: GitHub refused for another reason, or didn't answer.
        pydantic.ValidationError: GitHub's answer isn't shaped as asked.
    """
    variables = {"owner": owner, "repo": repo, "number": number}
    try:
        data = await github.async_graphql(_ITEMS_QUERY, variables)
    except GraphQLFailed as error:
        errors = error.response.errors or []
        if error.response.data is None or any(e.type != _HIDDEN_BOARD for e in errors):
            raise
        data = error.response.data
    issue = (data.get("repository") or {}).get("issue") or {}
    nodes = (issue.get("projectItems") or {}).get("nodes") or []
    items = [_Item.model_validate(node) for node in nodes if node is not None]
    return _Boards(items, hidden=len(items) < len(nodes))


async def _set_one(
    github: GitHub[AppInstallationAuthStrategy], item: _Item, field_id: str, value: dict[str, Any]
) -> bool:
    """Set one field of the story's item; False, logged, when GitHub refuses or doesn't answer."""
    variables = {"project": item.project.id, "item": item.id, "field": field_id, "value": value}
    try:
        await github.async_graphql(_UPDATE_MUTATION, variables)
    except GitHubException as error:
        logger.warning(
            "Could not set field %s on Projects board %s: %s",
            field_id,
            item.project.id,
            type(error).__name__,
        )
        return False
    return True


def _target(board_field: _Field | None, value: SingleValue) -> tuple[str, dict[str, Any]] | None:
    """The board field's id and the GraphQL value for ``value``; None if it can't hold it."""
    if board_field is None or board_field.id is None:
        return None
    field_value = _field_value(board_field, value)
    return None if field_value is None else (board_field.id, field_value)


async def _set_fields(
    github: GitHub[AppInstallationAuthStrategy],
    item: _Item,
    wanted: _Wanted,
) -> _FieldResult:
    """Set each wanted value on the board's empty field of that name; GitHub refusing one
    doesn't stop the others."""
    result = _FieldResult([], [], [], [])
    filled = {_key(value.field.name) for value in item.fieldValues.nodes if value and value.field}
    by_name = {_key(f.name): f for f in item.project.fields.nodes if f is not None}
    for field, label in ESTIMATE_FIELDS:
        if field not in wanted:
            continue
        target = _target(by_name.get(_key(label)), wanted[field])
        if _key(label) in filled:
            result.kept.append(field)
        elif target is None:
            result.missing.append(field)
        elif await _set_one(github, item, *target):
            result.written.append(field)
        else:
            result.failed.append(field)
    return result


def _reason(boards: _Boards, missing: bool, failed: bool) -> BoardReason | None:
    """Why values are left to copy. A board NikolAI can't reach comes first: it leaves every
    value to copy, whatever happened on the boards it reached."""
    if boards.hidden:
        return "no_board"
    if not boards.items:
        return "not_on_board"
    if failed:
        return "failed"
    return "fields_missing" if missing else None


async def set_board_estimates(
    github: GitHub[AppInstallationAuthStrategy],
    owner: str,
    repo: str,
    number: int,
    values: EstimateValues,
) -> BoardEstimates:
    """Set ``values`` on every board the story is on that the App can reach.

    A value is to copy unless every board the story is on has it now, set here or kept as it
    was: a board GitHub hides from the App leaves every value to copy.

    Raises:
        githubkit.exception.GitHubException: GitHub refused to list the boards, or didn't answer.
        pydantic.ValidationError: GitHub's answer isn't shaped as asked.
    """
    wanted = single_values(values)
    if not wanted:
        return BoardEstimates(boards=[], to_copy=EstimateValues(), reason=None)
    boards = await _board_items(github, owner, repo, number)
    outcomes: list[BoardOutcome] = []
    unset: set[EstimateField] = set() if boards.reached_all else set(wanted)
    missing = failed = False
    for item in boards.items:
        result = await _set_fields(github, item, wanted)
        project = item.project
        outcomes.append(
            BoardOutcome(
                title=project.title, url=project.url, written=result.written, kept=result.kept
            )
        )
        unset.update(result.missing, result.failed)
        missing, failed = missing or bool(result.missing), failed or bool(result.failed)
    return BoardEstimates(
        boards=outcomes,
        to_copy=_to_copy(wanted, unset),
        reason=_reason(boards, missing, failed),
    )


def _to_copy(wanted: _Wanted, fields: set[EstimateField]) -> EstimateValues:
    """Only the single-value estimates named in ``fields``."""
    return EstimateValues.model_validate(
        {field: value for field, value in wanted.items() if field in fields}
    )


def copy_all(values: EstimateValues) -> BoardEstimates:
    """Every single-value estimate to copy, when NikolAI couldn't read the boards."""
    return BoardEstimates(
        boards=[], to_copy=values.model_copy(update={"tasks": []}), reason="failed"
    )
