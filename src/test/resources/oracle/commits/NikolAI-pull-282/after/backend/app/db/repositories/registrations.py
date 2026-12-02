"""Which GitHub repositories NikolAI serves: those registered to an active team.

A repository the App was installed on is served only once an instructor links it to a course
team (US-10.1), so an unclaimed installation doesn't get reviews. Repositories an operator
registered (no installer) are served as before.
"""

# AI contribution: 50%

from typing import cast
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.rows import DictRow

from app.db.repositories.feedback import RegisteredRepository

# The rule in the module docstring, for the repository ``r`` of the team ``t``.
_SERVED = """r.archived_at IS NULL AND t.archived_at IS NULL
     AND (t.course_id IS NOT NULL OR r.installed_by_login IS NULL)"""
_ACTIVE_REPOSITORY_SQL = f"""SELECT r.id FROM repositories r JOIN teams t ON t.id = r.team_id
   WHERE r.github_repository_id = %s AND {_SERVED}"""  # noqa: S608 (only a constant)


async def active_repository_id(
    connection: AsyncConnection[DictRow], github_repository_id: int, *, lock: bool = False
) -> UUID | None:
    """Our ID of the repository, or None unless NikolAI serves it (see the module docstring).

    ``lock`` keeps the repository row locked until the caller's transaction ends.
    """
    query = _ACTIVE_REPOSITORY_SQL + (" FOR UPDATE OF r" if lock else "")
    cursor = await connection.execute(query, (github_repository_id,))
    row = await cursor.fetchone()
    return None if row is None else UUID(str(row["id"]))


async def served_repositories(connection: AsyncConnection[DictRow]) -> list[RegisteredRepository]:
    """Every repository NikolAI serves, for work no webhook starts (the daily burndown, #254)."""
    cursor = await connection.execute(
        # Only the module constant is interpolated.
        "SELECT r.id, r.team_id, r.full_name FROM repositories r"  # noqa: S608
        f" JOIN teams t ON t.id = r.team_id WHERE {_SERVED} ORDER BY r.full_name, r.id"
    )
    return [
        RegisteredRepository(
            cast(UUID, row["id"]), cast(UUID, row["team_id"]), cast(str, row["full_name"])
        )
        for row in await cursor.fetchall()
    ]
