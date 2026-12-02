"""The daily burndown loop (#254): it records each UTC day once and keeps going after a failure.

The loop runs with a fixed calendar, a sleep that ends the test after a few checks and a
recorder that only notes which days it was asked for; no database or GitHub is needed.
"""

# AI contribution: 50%

import asyncio
import datetime as dt
from collections.abc import Iterator

import pytest

from app.core.config import Settings
from app.services.burndown import run_burndown_worker

MONDAY = dt.date(2026, 11, 23)
TUESDAY = dt.date(2026, 11, 24)


def run(days: list[dt.date], *, failing: set[dt.date] | None = None) -> list[dt.date]:
    """Run the loop for one check per item of ``days``; the days it asked to record."""
    calendar: Iterator[dt.date] = iter(days)
    asked: list[dt.date] = []
    checks = len(days)

    async def record(_settings: Settings, on: dt.date) -> None:
        asked.append(on)
        if on in (failing or set()) and asked.count(on) == 1:
            raise RuntimeError("GitHub is down")

    async def sleep(_seconds: float) -> None:
        nonlocal checks
        checks -= 1
        if checks == 0:
            raise asyncio.CancelledError

    with pytest.raises(asyncio.CancelledError):
        asyncio.run(
            run_burndown_worker(
                Settings(), today=lambda: next(calendar), sleep=sleep, record=record
            )
        )
    return asked


def test_records_each_day_once_however_often_it_checks() -> None:
    assert run([MONDAY, MONDAY, MONDAY, TUESDAY, TUESDAY]) == [MONDAY, TUESDAY]


def test_a_failed_day_is_tried_again_at_the_next_check(caplog: pytest.LogCaptureFixture) -> None:
    assert run([MONDAY, MONDAY, MONDAY], failing={MONDAY}) == [MONDAY, MONDAY]
    assert "Burndown snapshot of 2026-11-23 failed" in caplog.text
