// AI contribution: 50%
/**
 * One milestone's burndown (#254) as a chart: the open story points per day, the total points
 * (so a scope jump shows as a step up) and the ideal line from the milestone's start down to zero
 * on its due date. The same numbers are in a table under it, for screen readers and for exact
 * values, followed by the scope jumps and the stories without points. A day with no snapshot (the
 * server was down all that day) leaves a gap in the lines and is named, never drawn across.
 */

import type { Burndown, BurndownDay, UnpointedStory } from "@nikolai/api-client";

const DAY_MS = 86_400_000;
const WIDTH = 560;
const HEIGHT = 220;
const PAD = { left: 36, right: 12, top: 12, bottom: 28 };

/** A `YYYY-MM-DD` date as a whole number of days, so dates space out evenly. */
function dayNumber(date: string): number {
  return Date.parse(`${date}T00:00:00Z`) / DAY_MS;
}

/** Maps days and points onto the chart's area. */
function scale(burndown: Burndown, days: BurndownDay[]) {
  const dates = days.map((day) => dayNumber(day.date));
  if (burndown.ideal !== null)
    dates.push(dayNumber(burndown.ideal.start), dayNumber(burndown.ideal.due));
  const start = Math.min(...dates);
  const span = Math.max(Math.max(...dates) - start, 1);
  const top = Math.max(1, burndown.ideal?.points ?? 0, ...days.map((day) => day.total_points));
  const width = WIDTH - PAD.left - PAD.right;
  const height = HEIGHT - PAD.top - PAD.bottom;
  return {
    top,
    x: (date: string) => PAD.left + ((dayNumber(date) - start) / span) * width,
    y: (points: number) => PAD.top + (1 - points / top) * height,
  };
}

/** The days split where one or more days have no snapshot, so no line is drawn across a gap. */
function runs(days: BurndownDay[]): BurndownDay[][] {
  const result: BurndownDay[][] = [];
  days.forEach((day, index) => {
    const previous = days[index - 1];
    if (previous === undefined || dayNumber(day.date) - dayNumber(previous.date) > 1) {
      result.push([day]);
    } else {
      result[result.length - 1]?.push(day);
    }
  });
  return result;
}

/** The days between the first and last snapshot that have none (a day the server was down). */
function missingDays(days: BurndownDay[]): string[] {
  const recorded = new Set(days.map((day) => day.date));
  const first = days[0];
  const last = days[days.length - 1];
  if (first === undefined || last === undefined) return [];
  const missing: string[] = [];
  for (let dayIndex = dayNumber(first.date) + 1; dayIndex < dayNumber(last.date); dayIndex += 1) {
    const date = new Date(dayIndex * DAY_MS).toISOString().slice(0, 10);
    if (!recorded.has(date)) missing.push(date);
  }
  return missing;
}

function line(points: [number, number][]): string {
  return points.map(([x, y]) => `${x.toFixed(1)},${y.toFixed(1)}`).join(" ");
}

export function BurndownChart({ burndown }: { burndown: Burndown }) {
  const { days, ideal } = burndown;
  const latest = days[days.length - 1];
  // A jump is a day with stories new since the day before; their points may be none.
  const jumps = days.filter((day) => day.added_stories.length > 0);
  const missing = missingDays(days);
  return (
    <>
      {latest !== undefined && (
        <p>
          {latest.open_points} of {latest.total_points} story points still open on {latest.date}.
        </p>
      )}
      <ChartLines burndown={burndown} jumps={jumps} />
      <Legend ideal={ideal} />
      {missing.length > 0 && <p className="muted">No snapshot on {missing.join(", ")}.</p>}
      <PointsTable days={days} />
      <ScopeJumps jumps={jumps} />
      <Unpointed stories={burndown.unpointed} />
    </>
  );
}

/** The axes, the ideal line, the total and open points, and a dot on each scope jump. */
function ChartLines({ burndown, jumps }: { burndown: Burndown; jumps: BurndownDay[] }) {
  const { days, ideal } = burndown;
  const { top, x, y } = scale(burndown, days);
  return (
    <svg
      className="burndown-chart"
      viewBox={`0 0 ${String(WIDTH)} ${String(HEIGHT)}`}
      role="img"
      aria-label={`Burndown of ${burndown.milestone_title ?? "the milestone"}`}
    >
      <line className="axis" x1={PAD.left} y1={y(0)} x2={WIDTH - PAD.right} y2={y(0)} />
      <line className="axis" x1={PAD.left} y1={y(top)} x2={PAD.left} y2={y(0)} />
      <text x={PAD.left - 6} y={y(top) + 4} textAnchor="end">
        {top}
      </text>
      <text x={PAD.left - 6} y={y(0) + 4} textAnchor="end">
        0
      </text>
      {ideal !== null && (
        <polyline
          className="ideal"
          points={line([
            [x(ideal.start), y(ideal.points)],
            [x(ideal.due), y(0)],
          ])}
        />
      )}
      {runs(days).map((run) => (
        <Run key={run[0]?.date} run={run} x={x} y={y} />
      ))}
      {jumps.map((day) => (
        <circle key={day.date} className="jump" cx={x(day.date)} cy={y(day.total_points)} r={4} />
      ))}
    </svg>
  );
}

/** One run of consecutive days as the total and open lines. A day with no snapshot on either
 *  side is drawn as a point, since a line of one point shows nothing. */
function Run({
  run,
  x,
  y,
}: {
  run: BurndownDay[];
  x: (date: string) => number;
  y: (points: number) => number;
}) {
  const [only] = run;
  if (run.length === 1 && only !== undefined) {
    return (
      <g>
        <circle className="total" cx={x(only.date)} cy={y(only.total_points)} r={2.5} />
        <circle className="open" cx={x(only.date)} cy={y(only.open_points)} r={2.5} />
      </g>
    );
  }
  return (
    <g>
      <polyline className="total" points={line(run.map((d) => [x(d.date), y(d.total_points)]))} />
      <polyline className="open" points={line(run.map((d) => [x(d.date), y(d.open_points)]))} />
    </g>
  );
}

function Legend({ ideal }: { ideal: Burndown["ideal"] }) {
  if (ideal === null) {
    return (
      <>
        <p className="muted burndown-legend">
          <span className="open">Open points</span> · <span className="total">Total points</span>
        </p>
        <p className="muted">This milestone has no due date, so there is no ideal line.</p>
      </>
    );
  }
  return (
    <p className="muted burndown-legend">
      <span className="open">Open points</span> · <span className="total">Total points</span> ·{" "}
      <span className="ideal">
        Ideal, {ideal.start} to {ideal.due}
      </span>
    </p>
  );
}

function PointsTable({ days }: { days: BurndownDay[] }) {
  return (
    <details>
      <summary>Points per day</summary>
      <table>
        <thead>
          <tr>
            <th scope="col">Day</th>
            <th scope="col">Open points</th>
            <th scope="col">Total points</th>
          </tr>
        </thead>
        <tbody>
          {days.map((day) => (
            <tr key={day.date}>
              <th scope="row">{day.date}</th>
              <td>{day.open_points}</td>
              <td>{day.total_points}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </details>
  );
}

/** One scope jump in words. Stories added with no points yet are named as added, not as "+0
 *  points", which would read like a mistake. */
function jumpText(day: BurndownDay): string {
  const stories = day.added_stories.map((number) => `#${String(number)}`).join(", ");
  if (day.added_points === 0) return `${day.date}: stories ${stories} added, without points yet`;
  return `${day.date}: +${String(day.added_points)} points, stories ${stories}`;
}

function ScopeJumps({ jumps }: { jumps: BurndownDay[] }) {
  if (jumps.length === 0) return null;
  return (
    <>
      <h4>Scope added during the iteration</h4>
      <ul>
        {jumps.map((day) => (
          <li key={day.date}>{jumpText(day)}</li>
        ))}
      </ul>
    </>
  );
}

function Unpointed({ stories }: { stories: UnpointedStory[] }) {
  if (stories.length === 0) return null;
  return (
    <>
      <h4>Stories without points ({stories.length})</h4>
      <p className="muted">These aren't counted in the chart until their story points are set.</p>
      <ul>
        {stories.map((story) => (
          <li key={story.number}>
            <a href={story.url} target="_blank" rel="noreferrer">
              #{story.number} {story.title}
            </a>
            {story.state === "closed" && " (closed)"}
          </li>
        ))}
      </ul>
    </>
  );
}
