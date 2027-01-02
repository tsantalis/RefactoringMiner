// AI contribution: 50%
/**
 * Suggested assignees in the ticket list (#251): the capacity warning naming who has more work
 * than time, each draft story's suggestion with a button that only fills in the picker, and each
 * created story's flag with a button that reassigns it on GitHub. Staff read them with no buttons.
 */

import type { StoryAssignees, TicketAssignees } from "@nikolai/api-client";

function hours(value: number): string {
  return `${String(value)} h`;
}

function sentence(names: string[], one: string, many: string): string {
  return `${names.join(", ")} ${names.length === 1 ? one : many}`;
}

/** Who is overloaded and by how much, who can't be suggested, and why some stories get nobody. */
export function CapacityWarning({ data }: { data: TicketAssignees | null }) {
  if (data === null) return null;
  const { overloaded, shortfall_hours, no_availability, undated_milestones } = data;
  if (overloaded.length + no_availability.length + undated_milestones.length === 0) {
    if (shortfall_hours === 0) return null;
  }
  const several = new Set(overloaded.map((item) => item.milestone_number)).size > 1;
  const names = overloaded.map(
    (item) =>
      `${item.login} (${hours(item.work_hours)} of ${hours(item.capacity_hours)}` +
      `${several ? ` in milestone #${String(item.milestone_number)}` : ""})`,
  );
  return (
    <div className="notice" role="alert" aria-label="Capacity warning">
      {names.length > 0 && <p>More work than time: {names.join(", ")}.</p>}
      {shortfall_hours > 0 && (
        <p>
          The plan has {hours(shortfall_hours)} more work than time. Drop or move stories, or ask
          who can set aside more time.
        </p>
      )}
      {no_availability.length > 0 && (
        <p>
          {sentence(no_availability, "hasn't", "haven't")} entered availability, so no stories are
          suggested to them.
        </p>
      )}
      {undated_milestones.length > 0 && (
        <p>
          {sentence(undated_milestones, "has", "have")} no due date, so their stories get no
          suggestion.
        </p>
      )}
    </div>
  );
}

const UNKNOWN_MILESTONE =
  "No suggestion: its milestone has no due date or isn't on GitHub, so nobody's time for it is known.";

/** A draft story's suggestion; using it only changes the picker, saved with the list. */
export function DraftSuggestion({
  name,
  entry,
  current,
  canPlan,
  onUse,
}: {
  name: string;
  entry: StoryAssignees | undefined;
  current: string | null;
  canPlan: boolean;
  onUse: (login: string) => void;
}) {
  const suggested = entry?.suggested ?? null;
  if (entry?.capacity_unknown === true) return <p className="muted">{UNKNOWN_MILESTONE}</p>;
  if (suggested === null) return null;
  return (
    <p className="muted ticket-suggestion">
      <span>Suggested: {suggested}</span>{" "}
      {canPlan && current !== suggested && (
        <button
          className="button small"
          aria-label={`Use the suggestion for ${name}`}
          onClick={() => {
            onUse(suggested);
          }}
        >
          Use suggestion
        </button>
      )}
    </p>
  );
}

function flagText(entry: StoryAssignees): string | null {
  const who = entry.assignees.join(", ");
  if (entry.flag === "left_team") return `${who} is no longer on the team.`;
  if (entry.flag === "over_capacity") return `${who} no longer has the time for this story.`;
  return null;
}

/** A created story's assignee and flag, and the button that hands it to the suggestion. */
export function CreatedSuggestion({
  name,
  entry,
  canPlan,
  applying,
  onApply,
}: {
  name: string;
  entry: StoryAssignees | undefined;
  canPlan: boolean;
  applying: boolean;
  onApply: (login: string) => void;
}) {
  if (entry === undefined) return null;
  const assignees = entry.assignees;
  const flag = flagText(entry);
  const suggested = entry.suggested ?? null;
  return (
    <p className="muted">
      {assignees.length > 0 ? `Assigned to ${assignees.join(", ")}.` : "Nobody is assigned."}{" "}
      {flag !== null && <span className="error">{flag}</span>}{" "}
      {suggested !== null && <span>Suggested: {suggested}</span>}{" "}
      {flag !== null && suggested === null && <span>Nobody else has room for it.</span>}{" "}
      {entry.capacity_unknown && <span>{UNKNOWN_MILESTONE}</span>}{" "}
      {canPlan && suggested !== null && (
        <button
          className="button small"
          disabled={applying}
          onClick={() => {
            onApply(suggested);
          }}
        >
          Assign {name} to {suggested}
        </button>
      )}
    </p>
  );
}
