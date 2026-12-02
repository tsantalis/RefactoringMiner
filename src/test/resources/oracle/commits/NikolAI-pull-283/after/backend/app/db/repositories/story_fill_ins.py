"""A user story's latest "Fill in" and the rules the database enforces for it (#252, #253).

Each write is one conditional statement, so two clicks can't both win: only one request moves a
story's fill-in to ``running``, and only one confirm moves a completed suggestion to
``writing``. A suggestion still running, or a write still holding ``writing``, past the model
budget was interrupted: the first can be asked for again, the second confirmed again.
"""

# AI contribution: 50%

from collections.abc import Sequence
from datetime import datetime
from typing import Any, Final, NamedTuple
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.rows import DictRow
from psycopg.types.json import Jsonb

from app.github.project_board import BoardEstimates
from app.github.story_sections import EstimateValues, WrittenEstimates


class FillInRun(NamedTuple):
    """One request for a story's suggestion, named by when it started, so the answer to a run
    interrupted and asked for again is never stored over the newer one's."""

    repository_id: UUID
    issue_number: int
    started_at: datetime


_COLUMNS: Final = (
    "issue_number, status, failure_code, failure_reason, suggestion, written, kept, board"
)


def _stored(values: EstimateValues) -> Jsonb:
    return Jsonb(values.model_dump(mode="json"))


async def mark_stale_fill_ins(
    connection: AsyncConnection[DictRow], repository_id: UUID, older_than: datetime
) -> None:
    """A suggestion or a write still running past ``older_than`` was interrupted."""
    await connection.execute(
        """UPDATE story_fill_ins
           SET status = CASE status WHEN 'running' THEN 'interrupted' ELSE 'completed' END,
               updated_at = now()
           WHERE repository_id = %s AND status IN ('running', 'writing')
             AND updated_at < %s""",
        (repository_id, older_than),
    )


async def find_fill_ins(
    connection: AsyncConnection[DictRow], repository_id: UUID, issue_numbers: Sequence[int]
) -> dict[int, dict[str, Any]]:
    """The latest fill-in of each of these stories that has one, by issue number."""
    cursor = await connection.execute(
        f"SELECT {_COLUMNS} FROM story_fill_ins "  # noqa: S608
        "WHERE repository_id = %s AND issue_number = ANY(%s)",
        (repository_id, list(issue_numbers)),
    )
    return {row["issue_number"]: row for row in await cursor.fetchall()}


async def start_fill_in(
    connection: AsyncConnection[DictRow],
    repository_id: UUID,
    issue_number: int,
    requested_by: UUID,
) -> datetime | None:
    """Mark the story's fill-in running and return when it started; None while one is already
    running or being written.

    Any other fill-in, including a written one, is replaced: a student asks again when the
    story still has empty fields.
    """
    cursor = await connection.execute(
        """INSERT INTO story_fill_ins (repository_id, issue_number, requested_by_user_id)
           VALUES (%s, %s, %s)
           ON CONFLICT (repository_id, issue_number) DO UPDATE SET
               status = 'running', requested_by_user_id = EXCLUDED.requested_by_user_id,
               failure_code = NULL, failure_reason = NULL, suggestion = NULL,
               written = NULL, kept = NULL, board = NULL, written_by_user_id = NULL,
               created_at = now(), updated_at = now()
           WHERE story_fill_ins.status NOT IN ('running', 'writing')
           RETURNING created_at""",
        (repository_id, issue_number, requested_by),
    )
    row = await cursor.fetchone()
    return None if row is None else row["created_at"]


async def save_fill_in_failure(
    connection: AsyncConnection[DictRow], run: FillInRun, code: str, reason: str
) -> None:
    """Store why no suggestion could be made, with the reason the dashboard shows."""
    await connection.execute(
        """UPDATE story_fill_ins
           SET status = 'failed', failure_code = %s, failure_reason = %s, updated_at = now()
           WHERE repository_id = %s AND issue_number = %s AND status = 'running'
             AND created_at = %s""",
        (code, reason, *run),
    )


async def save_suggestion(
    connection: AsyncConnection[DictRow], run: FillInRun, suggestion: EstimateValues
) -> None:
    """Store the validated suggestion; one interrupted meanwhile stays interrupted."""
    await connection.execute(
        """UPDATE story_fill_ins
           SET status = 'completed', suggestion = %s, updated_at = now()
           WHERE repository_id = %s AND issue_number = %s AND status = 'running'
             AND created_at = %s""",
        (_stored(suggestion), *run),
    )


async def start_writing(
    connection: AsyncConnection[DictRow], repository_id: UUID, issue_number: int
) -> bool:
    """Claim a completed suggestion for one confirm; False when there is none to confirm."""
    cursor = await connection.execute(
        """UPDATE story_fill_ins SET status = 'writing', updated_at = now()
           WHERE repository_id = %s AND issue_number = %s AND status = 'completed'
           RETURNING issue_number""",
        (repository_id, issue_number),
    )
    return await cursor.fetchone() is not None


async def stop_writing(
    connection: AsyncConnection[DictRow], repository_id: UUID, issue_number: int
) -> None:
    """Hand the suggestion back after a write GitHub refused, so it can be confirmed again."""
    await connection.execute(
        """UPDATE story_fill_ins SET status = 'completed', updated_at = now()
           WHERE repository_id = %s AND issue_number = %s AND status = 'writing'""",
        (repository_id, issue_number),
    )


async def save_written(
    connection: AsyncConnection[DictRow],
    repository_id: UUID,
    issue_number: int,
    result: WrittenEstimates,
    board: BoardEstimates,
    written_by: UUID,
) -> None:
    """Record the values a confirm wrote, those it kept out because their field was filled, and
    where they went on the Projects boards."""
    await connection.execute(
        """UPDATE story_fill_ins
           SET status = 'written', written = %s, kept = %s, board = %s,
               written_by_user_id = %s, updated_at = now()
           WHERE repository_id = %s AND issue_number = %s AND status = 'writing'""",
        (
            _stored(result.written),
            _stored(result.kept),
            Jsonb(board.model_dump(mode="json")),
            written_by,
            repository_id,
            issue_number,
        ),
    )
