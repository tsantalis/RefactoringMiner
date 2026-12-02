"""Planning session rows and the rules the database enforces (#246).

The partial unique index on ``planning_session_issues(issue_id) WHERE released_at IS NULL`` is
the single source of truth for "a brainstorm issue is in at most one active planning session":
two concurrent starts can both insert a planning session, but only one can claim an issue. The loser
reads the winner's planning session id from the index, so the API can say which one has it.
The running-round index does the same for a second submit while a round is being written.
"""

# AI contribution: 50%

from collections.abc import Sequence
from datetime import datetime
from typing import Any, Final, cast
from uuid import UUID

from psycopg import AsyncConnection
from psycopg.errors import UniqueViolation
from psycopg.rows import DictRow
from psycopg.types.json import Jsonb

from app.agents.planning_session import PlanningQuestion
from app.db.models.planning_sessions import (
    ABANDONED_PLANNING_SESSION_STATUS,
    INTERVIEWING_PLANNING_SESSION_STATUS,
    PlanningMilestone,
)

_PLANNING_SESSION_COLUMNS = (
    "s.id, s.repository_id, s.milestone_number, s.milestone_title, s.milestone_due_on, "
    "s.status, s.driver_user_id, u.github_login AS driver_login, s.created_at, s.updated_at"
)
# An abandoned planning session is finished: no further takeover, answer or abandon is allowed.
_STILL_ACTIVE: Final = f"status <> '{ABANDONED_PLANNING_SESSION_STATUS}'"
_INTERVIEWING: Final = f"status = '{INTERVIEWING_PLANNING_SESSION_STATUS}'"


class IssueAlreadyClaimedError(Exception):
    """Another planning session already holds an issue the student tried to claim."""

    def __init__(self, planning_session_id: UUID) -> None:
        super().__init__("A brainstorm issue is already in a planning session")
        self.planning_session_id = planning_session_id


async def active_claims(
    connection: AsyncConnection[DictRow], issue_ids: Sequence[UUID]
) -> dict[UUID, UUID]:
    """The active claim on each of ``issue_ids``, keyed by issue id."""
    if not issue_ids:
        return {}
    cursor = await connection.execute(
        """SELECT issue_id, planning_session_id FROM planning_session_issues
           WHERE released_at IS NULL AND issue_id = ANY(%s)""",
        (list(issue_ids),),
    )
    rows = await cursor.fetchall()
    return {cast(UUID, row["issue_id"]): cast(UUID, row["planning_session_id"]) for row in rows}


async def create_with_claims(
    connection: AsyncConnection[DictRow],
    *,
    repository_id: UUID,
    milestone: PlanningMilestone,
    issue_ids: Sequence[UUID],
    driver_id: UUID,
) -> tuple[UUID, dict[str, Any]]:
    """Create a planning session, its claims and its first round in one transaction.

    Raises:
        IssueAlreadyClaimedError: the unique index rejected one of the claims.
    """
    try:
        async with connection.transaction():
            cursor = await connection.execute(
                """INSERT INTO planning_sessions
                    (repository_id, milestone_number, milestone_title, milestone_due_on,
                     driver_user_id)
                    VALUES (%s, %s, %s, %s, %s) RETURNING id""",
                (
                    repository_id,
                    milestone.number,
                    milestone.title,
                    milestone.due_on,
                    driver_id,
                ),
            )
            row = await cursor.fetchone()
            if row is None:
                raise RuntimeError("Planning session insert returned no id")
            planning_session_id = cast(UUID, row["id"])
            for issue_id in issue_ids:
                await connection.execute(
                    """INSERT INTO planning_session_issues (planning_session_id, issue_id)
                       VALUES (%s, %s)""",
                    (planning_session_id, issue_id),
                )
            round_row = await create_running_round(connection, planning_session_id, 1, driver_id)
            return planning_session_id, round_row
    except UniqueViolation as error:
        claims = await active_claims(connection, issue_ids)
        if not claims:
            raise RuntimeError(
                "A planning session claim conflicted without an active claim"
            ) from error
        raise IssueAlreadyClaimedError(next(iter(claims.values()))) from error


async def claimed_issue_ids(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> set[UUID]:
    """The issues a planning session actively holds, for an exact resume match."""
    cursor = await connection.execute(
        """SELECT issue_id FROM planning_session_issues
           WHERE planning_session_id = %s AND released_at IS NULL""",
        (planning_session_id,),
    )
    return {cast(UUID, row["issue_id"]) for row in await cursor.fetchall()}


async def claimed_issue_numbers(
    connection: AsyncConnection[DictRow], repository_ids: Sequence[UUID]
) -> dict[tuple[UUID, int], UUID]:
    """Which active planning session holds each claimed issue, keyed by repo and issue number."""
    if not repository_ids:
        return {}
    cursor = await connection.execute(
        """SELECT r.id AS repository_id, i.issue_number AS number,
                  psi.planning_session_id AS claimant
           FROM planning_session_issues psi
           JOIN issues i ON i.id = psi.issue_id
           JOIN repositories r ON r.id = i.repository_id
           WHERE psi.released_at IS NULL AND r.id = ANY(%s)""",
        (list(repository_ids),),
    )
    rows = await cursor.fetchall()
    return {
        (cast(UUID, row["repository_id"]), int(row["number"])): cast(UUID, row["claimant"])
        for row in rows
    }


async def find_planning_session(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> dict[str, Any] | None:
    """The planning session row, or None when the id is not one."""
    cursor = await connection.execute(
        f"""SELECT {_PLANNING_SESSION_COLUMNS} FROM planning_sessions s
            JOIN users u ON u.id = s.driver_user_id WHERE s.id = %s""",  # noqa: S608
        (planning_session_id,),
    )
    return await cursor.fetchone()


async def team_planning_sessions(
    connection: AsyncConnection[DictRow], team_id: UUID
) -> list[dict[str, Any]]:
    """A team's planning sessions, newest activity first, for the Planning sessions list."""
    cursor = await connection.execute(
        """SELECT s.id, s.status, s.milestone_number, s.milestone_title, s.milestone_due_on,
                  s.updated_at, r.full_name AS repository,
                  u.id AS driver_id, u.github_login AS driver_login
           FROM planning_sessions s
           JOIN repositories r ON r.id = s.repository_id
           JOIN users u ON u.id = s.driver_user_id
           WHERE r.team_id = %s
           ORDER BY s.updated_at DESC, s.id DESC""",
        (team_id,),
    )
    return await cursor.fetchall()


async def repository_of(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> UUID | None:
    """The repository this planning session belongs to, for the access check."""
    cursor = await connection.execute(
        "SELECT repository_id FROM planning_sessions WHERE id = %s", (planning_session_id,)
    )
    row = await cursor.fetchone()
    return cast(UUID | None, row["repository_id"]) if row is not None else None


async def planning_session_milestone(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> int | None:
    """The GitHub milestone number a planning session was started for."""
    cursor = await connection.execute(
        "SELECT milestone_number FROM planning_sessions WHERE id = %s", (planning_session_id,)
    )
    row = await cursor.fetchone()
    return int(row["milestone_number"]) if row is not None else None


async def planning_session_issues(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> list[dict[str, Any]]:
    """A planning session's issues: number, title and the claim that holds each one."""
    cursor = await connection.execute(
        """SELECT i.issue_number AS number, i.title,
                  psi.planning_session_id AS claimant
           FROM planning_session_issues psi
           JOIN issues i ON i.id = psi.issue_id
           WHERE psi.planning_session_id = %s
           ORDER BY i.issue_number""",
        (planning_session_id,),
    )
    return await cursor.fetchall()


async def find_round(
    connection: AsyncConnection[DictRow], planning_session_id: UUID, number: int
) -> dict[str, Any] | None:
    """One round of a planning session, or None when it has no such round."""
    cursor = await connection.execute(
        """SELECT id, number, status, failure_code, failure_reason, created_at, finished_at
           FROM planning_rounds WHERE planning_session_id = %s AND number = %s""",
        (planning_session_id, number),
    )
    return await cursor.fetchone()


async def latest_round(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> dict[str, Any] | None:
    """The newest round of a planning session, or None before its first one."""
    cursor = await connection.execute(
        """SELECT id, number, status, failure_code, failure_reason, created_at, finished_at
           FROM planning_rounds WHERE planning_session_id = %s ORDER BY number DESC LIMIT 1""",
        (planning_session_id,),
    )
    return await cursor.fetchone()


async def all_rounds(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> list[dict[str, Any]]:
    """Every round of a planning session, oldest first, with its answers."""
    cursor = await connection.execute(
        """SELECT id, number, status, failure_code, failure_reason, created_at, finished_at
           FROM planning_rounds WHERE planning_session_id = %s ORDER BY number""",
        (planning_session_id,),
    )
    return await cursor.fetchall()


async def next_round_number(connection: AsyncConnection[DictRow], planning_session_id: UUID) -> int:
    """The number for the next round, after any failed attempt already stored."""
    cursor = await connection.execute(
        """SELECT COALESCE(MAX(number), 0) + 1 AS next
           FROM planning_rounds WHERE planning_session_id = %s""",
        (planning_session_id,),
    )
    row = cast(dict[str, Any], await cursor.fetchone())
    return int(row["next"])


async def running_round(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> dict[str, Any] | None:
    """The round being written now, if any."""
    cursor = await connection.execute(
        """SELECT id, number, status, failure_code, failure_reason, created_at
           FROM planning_rounds
           WHERE planning_session_id = %s AND status = 'running'""",
        (planning_session_id,),
    )
    return await cursor.fetchone()


async def create_running_round(
    connection: AsyncConnection[DictRow],
    planning_session_id: UUID,
    number: int,
    requested_by: UUID,
) -> dict[str, Any]:
    """Start a round. The running-round index refuses a second one at the same time."""
    cursor = await connection.execute(
        """INSERT INTO planning_rounds (planning_session_id, number, requested_by_user_id)
           VALUES (%s, %s, %s)
           RETURNING id, number, status, failure_code, failure_reason, created_at""",
        (planning_session_id, number, requested_by),
    )
    return cast(dict[str, Any], await cursor.fetchone())


async def mark_stale_rounds(
    connection: AsyncConnection[DictRow], older_than: datetime, planning_session_id: UUID
) -> None:
    """A planning session's round still running past the model budget was interrupted."""
    await connection.execute(
        """UPDATE planning_rounds SET status = 'interrupted', finished_at = now()
           WHERE planning_session_id = %s AND status = 'running' AND created_at < %s""",
        (planning_session_id, older_than),
    )


async def finish_interview(connection: AsyncConnection[DictRow], planning_session_id: UUID) -> None:
    """Move an interview with no questions left on to writing its spec."""
    await connection.execute(
        f"""UPDATE planning_sessions SET status = 'writing_spec', updated_at = now()
           WHERE id = %s AND {_INTERVIEWING}""",  # noqa: S608
        (planning_session_id,),
    )


async def set_driver(
    connection: AsyncConnection[DictRow], planning_session_id: UUID, driver_id: UUID
) -> bool:
    """Hand the planning session to another student; answers keep their own author."""
    cursor = await connection.execute(
        f"""UPDATE planning_sessions SET driver_user_id = %s, updated_at = now()
            WHERE id = %s AND {_STILL_ACTIVE} RETURNING id""",  # noqa: S608
        (driver_id, planning_session_id),
    )
    return await cursor.fetchone() is not None


async def abandon_planning_session(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> bool:
    """End a planning session and release every brainstorm issue it still holds."""
    async with connection.transaction():
        cursor = await connection.execute(
            f"""UPDATE planning_sessions
                SET status = '{ABANDONED_PLANNING_SESSION_STATUS}', updated_at = now()
                WHERE id = %s AND {_STILL_ACTIVE} RETURNING id""",  # noqa: S608
            (planning_session_id,),
        )
        if await cursor.fetchone() is None:
            return False
        await connection.execute(
            """UPDATE planning_session_issues SET released_at = now()
               WHERE planning_session_id = %s AND released_at IS NULL""",
            (planning_session_id,),
        )
    return True


async def save_questions(
    connection: AsyncConnection[DictRow],
    planning_round_id: UUID,
    questions: Sequence[PlanningQuestion],
    *,
    planning_session_id: UUID,
    finish: bool = False,
) -> bool:
    """Store a validated round, or return False if the planning session was abandoned first."""
    async with connection.transaction():
        cursor = await connection.execute(
            """SELECT status FROM planning_sessions WHERE id = %s FOR UPDATE""",
            (planning_session_id,),
        )
        status = await cursor.fetchone()
        if status is None or status["status"] == ABANDONED_PLANNING_SESSION_STATUS:
            await connection.execute(
                """UPDATE planning_rounds SET status = 'interrupted', finished_at = now()
                   WHERE id = %s AND status = 'running'""",
                (planning_round_id,),
            )
            return False
        for number, question in enumerate(questions, start=1):
            await connection.execute(
                """INSERT INTO planning_questions
                   (planning_round_id, number, text, options, recommended)
                   VALUES (%s, %s, %s, %s, %s)""",
                (
                    planning_round_id,
                    number,
                    question.text,
                    Jsonb(question.options),
                    question.recommended,
                ),
            )
        await connection.execute(
            """UPDATE planning_rounds SET status = 'completed', finished_at = now()
               WHERE id = %s""",
            (planning_round_id,),
        )
        if finish:
            await finish_interview(connection, planning_session_id)
    return True


async def save_failure(
    connection: AsyncConnection[DictRow],
    planning_round_id: UUID,
    code: str,
    reason: str,
) -> None:
    """Store why a round could not be written, so the dashboard can show and retry it."""
    await connection.execute(
        """UPDATE planning_rounds
           SET status = 'failed', failure_code = %s, failure_reason = %s, finished_at = now()
           WHERE id = %s""",
        (code, reason, planning_round_id),
    )


async def answered_questions(
    connection: AsyncConnection[DictRow], planning_session_id: UUID
) -> list[dict[str, Any]]:
    """Every earlier question with its stored answer, for grounding the next round."""
    cursor = await connection.execute(
        """SELECT r.number AS round_number, q.text AS question, q.options,
                  a.choice, a.free_text, u.github_login AS answered_by
           FROM planning_rounds r
           JOIN planning_questions q ON q.planning_round_id = r.id
           LEFT JOIN planning_answers a ON a.planning_question_id = q.id
           LEFT JOIN users u ON u.id = a.answered_by_user_id
           WHERE r.planning_session_id = %s AND r.status = 'completed'
           ORDER BY r.number, q.number""",
        (planning_session_id,),
    )
    return await cursor.fetchall()


async def round_questions(
    connection: AsyncConnection[DictRow], planning_round_id: UUID
) -> list[dict[str, Any]]:
    """A round's questions in the order they were asked."""
    cursor = await connection.execute(
        """SELECT id, text, options, recommended FROM planning_questions
           WHERE planning_round_id = %s ORDER BY number""",
        (planning_round_id,),
    )
    return await cursor.fetchall()


async def round_answers(
    connection: AsyncConnection[DictRow], planning_round_id: UUID
) -> list[dict[str, Any]]:
    """A round's answers with who gave each one."""
    cursor = await connection.execute(
        """SELECT a.planning_question_id AS question_id, u.github_login AS answered_by,
                  a.choice, a.free_text
           FROM planning_answers a
           JOIN planning_questions q ON q.id = a.planning_question_id
           JOIN users u ON u.id = a.answered_by_user_id
           WHERE q.planning_round_id = %s
           ORDER BY q.number""",
        (planning_round_id,),
    )
    return await cursor.fetchall()


async def save_answer(
    connection: AsyncConnection[DictRow],
    *,
    question_id: UUID,
    answered_by: UUID,
    choice: int | None,
    free_text: str | None,
) -> None:
    """Record or replace one member's answer to one question."""
    await connection.execute(
        """INSERT INTO planning_answers
           (planning_question_id, answered_by_user_id, choice, free_text)
           VALUES (%s, %s, %s, %s)
           ON CONFLICT (planning_question_id) DO UPDATE SET
               answered_by_user_id = EXCLUDED.answered_by_user_id,
               choice = EXCLUDED.choice, free_text = EXCLUDED.free_text,
               answered_at = now()""",
        (question_id, answered_by, choice, free_text),
    )
