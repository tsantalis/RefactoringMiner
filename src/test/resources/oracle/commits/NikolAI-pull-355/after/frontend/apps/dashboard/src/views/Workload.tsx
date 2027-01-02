// AI contribution: 50%
/**
 * How much of the proposed work each student has, updated as stories change hands. The bars
 * compare teammates with each other. Someone stands out once the stories they were given take more
 * than their time for a milestone, which only the server knows (#251). The server also counts the
 * stories it merely suggests to them, which the hours here leave out, so its list isn't enough.
 */

import type { TicketAssignees, TicketStory } from "@nikolai/api-client";
import { storyHours } from "../lib/planningTickets";
import { Avatar } from "./Avatar";

function hoursOf(stories: readonly TicketStory[]): number {
  return stories.reduce((total, story) => total + storyHours(story), 0);
}

export function Workload({
  stories,
  students,
  assignees,
}: {
  stories: readonly TicketStory[];
  students: readonly string[];
  assignees: TicketAssignees | null;
}) {
  if (students.length === 0) return null;
  const loads = students.map((login) => {
    const taken = stories.filter((story) => story.assignee === login);
    const over = (assignees?.overloaded ?? []).some(
      (item) =>
        item.login === login &&
        hoursOf(taken.filter((story) => story.milestone_number === item.milestone_number)) >
          item.capacity_hours,
    );
    return { login, hours: hoursOf(taken), over };
  });
  const most = Math.max(1, ...loads.map((load) => load.hours));
  return (
    <ul className="workload" aria-label="Team workload">
      {loads.map(({ login, hours, over }) => (
        <li key={login} className={over ? "over" : undefined}>
          <Avatar login={login} />
          <div className="workload-text">
            <span className="strong">{login}</span>
            <span className="muted">{hours} h</span>
            <span className="workload-bar" aria-hidden="true">
              <span style={{ width: `${String((hours / most) * 100)}%` }} />
            </span>
          </div>
        </li>
      ))}
    </ul>
  );
}
