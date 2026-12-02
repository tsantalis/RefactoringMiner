"""Database access for the daily burndown snapshots (#254)."""

# AI contribution: 50%

import datetime as dt
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.rows import DictRow
from psycopg.types.json import Jsonb

from app.db.models.burndown import MilestoneSnapshot


async def save_snapshot(
    connection: AsyncConnection[DictRow],
    repository_id: UUID,
    snapshot_date: dt.date,
    snapshot: MilestoneSnapshot,
) -> None:
    """Store the milestone's snapshot for ``snapshot_date``, replacing one already taken that
    day."""
    await connection.execute(
        """INSERT INTO burndown_snapshots
               (repository_id, milestone_number, snapshot_date, milestone_title, starts_at,
                due_at, open_points, total_points, story_points, unpointed)
           VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
           ON CONFLICT (repository_id, milestone_number, snapshot_date) DO UPDATE SET
               milestone_title = EXCLUDED.milestone_title, starts_at = EXCLUDED.starts_at,
               due_at = EXCLUDED.due_at, open_points = EXCLUDED.open_points,
               total_points = EXCLUDED.total_points, story_points = EXCLUDED.story_points,
               unpointed = EXCLUDED.unpointed, recorded_at = now()""",
        (
            repository_id,
            snapshot.milestone_number,
            snapshot_date,
            snapshot.milestone_title,
            snapshot.starts_at,
            snapshot.due_at,
            snapshot.open_points,
            snapshot.total_points,
            Jsonb({str(number): points for number, points in snapshot.story_points.items()}),
            Jsonb([story.model_dump() for story in snapshot.unpointed]),
        ),
    )


async def list_snapshots(
    connection: AsyncConnection[DictRow], repository_id: UUID, milestone_number: int
) -> list[tuple[dt.date, MilestoneSnapshot]]:
    """Every snapshot of the milestone, oldest day first."""
    cursor = await connection.execute(
        """SELECT snapshot_date, milestone_number, milestone_title, starts_at, due_at,
                  open_points, total_points, story_points, unpointed
           FROM burndown_snapshots WHERE repository_id = %s AND milestone_number = %s
           ORDER BY snapshot_date""",
        (repository_id, milestone_number),
    )
    return [
        (row["snapshot_date"], MilestoneSnapshot.model_validate(row))
        for row in await cursor.fetchall()
    ]
