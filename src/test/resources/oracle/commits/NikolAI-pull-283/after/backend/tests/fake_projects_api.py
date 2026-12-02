"""GitHub's Projects GraphQL API for "Fill in" on a board (#253), as the App reaches it.

Each ``FakeBoard`` is a Projects board the story's issue is on. A board NikolAI can't reach
answers as GitHub does when the App has no "Projects" permission on the board's owner: its item
is null, with a ``FORBIDDEN`` error. Field values set through ``updateProjectV2ItemFieldValue``
are kept in ``mutations``, as (board title, field name, value).
"""

# AI contribution: 50%

import json
from dataclasses import dataclass, field
from typing import Any

import httpx


@dataclass
class FakeField:
    """A board field: ``options`` makes it a single select, ``data_type`` says what else."""

    name: str
    data_type: str = "NUMBER"
    options: list[str] = field(default_factory=list)

    def node(self, board_id: str) -> dict[str, Any]:
        """The field as ``ProjectV2.fields`` lists it."""
        node: dict[str, Any] = {
            "id": f"{board_id}-{self.name}",
            "name": self.name,
            "dataType": "SINGLE_SELECT" if self.options else self.data_type,
        }
        if self.options:
            node["options"] = [
                {"id": f"{board_id}-{self.name}-{option}", "name": option}
                for option in self.options
            ]
        return node


def level_field(name: str) -> FakeField:
    """A Priority or Risk field with the template's options."""
    return FakeField(name, options=["High", "Medium", "Low"])


@dataclass
class FakeBoard:
    """A board the story is on. ``filled`` names the fields that already have a value there,
    ``reachable`` is False where the App has no Projects access, and ``failing`` names the
    fields whose update GitHub refuses."""

    title: str
    fields: list[FakeField]
    filled: set[str] = field(default_factory=set)
    reachable: bool = True
    failing: set[str] = field(default_factory=set)

    @property
    def id(self) -> str:
        return f"PVT_{self.title.replace(' ', '_')}"

    @property
    def url(self) -> str:
        return f"https://github.com/orgs/Pixel-Org/projects/{len(self.title)}"

    def item(self) -> dict[str, Any] | None:
        """The story's item on this board, as ``Issue.projectItems`` lists it."""
        if not self.reachable:
            return None
        return {
            "id": f"PVTI_{self.id}",
            "project": {
                "id": self.id,
                "title": self.title,
                "url": self.url,
                "fields": {"nodes": [each.node(self.id) for each in self.fields]},
            },
            "fieldValues": {
                "nodes": [{"field": {"name": name}} for name in sorted(self.filled)]
                + [{}],  # A value of a field type the query doesn't ask about.
            },
        }


class FakeProjects:
    """Answers the GraphQL requests "Fill in" makes about the boards in ``boards``."""

    def __init__(self) -> None:
        self.boards: list[FakeBoard] = []
        self.mutations: list[tuple[str, str, dict[str, Any]]] = []
        self.status: int | None = None

    def answer(self, request: httpx.Request) -> httpx.Response:
        if self.status is not None:
            return httpx.Response(self.status, json={"message": "Server Error"})
        payload = json.loads(request.content)
        variables: dict[str, Any] = payload.get("variables", {})
        if "updateProjectV2ItemFieldValue" in payload["query"]:
            return self._update(variables)
        return self._items()

    def _items(self) -> httpx.Response:
        nodes = [board.item() for board in self.boards]
        data = {"repository": {"issue": {"projectItems": {"nodes": nodes}}}}
        errors = [
            {
                "type": "FORBIDDEN",
                "path": ["repository", "issue", "projectItems", "nodes", index],
                "message": "Resource not accessible by integration",
            }
            for index, node in enumerate(nodes)
            if node is None
        ]
        return httpx.Response(200, json={"data": data, **({"errors": errors} if errors else {})})

    def _update(self, variables: dict[str, Any]) -> httpx.Response:
        board = next(board for board in self.boards if board.id == variables["project"])
        name = variables["field"].removeprefix(f"{board.id}-")
        if name in board.failing:
            error = {"type": "UNPROCESSABLE", "message": "Could not update the field"}
            return httpx.Response(200, json={"data": None, "errors": [error]})
        self.mutations.append((board.title, name, variables["value"]))
        item = {"projectV2Item": {"id": variables["item"]}}
        return httpx.Response(200, json={"data": {"updateProjectV2ItemFieldValue": item}})
