// AI contribution: 50%
/**
 * Pick one of the team's open milestones, for the planning page's cards that show one milestone
 * at a time: User stories (#252) and Burndown (#254). The milestones come from the planning
 * session options and load on their own, so a slow GitHub never hides the rest of the page. A
 * repository GitHub couldn't be read for is named, with a way to try again.
 */

import { Fragment, useCallback, useState, type ReactNode } from "react";
import type { PlanningSessionRepositoryOptions } from "@nikolai/api-client";
import type { DashboardClient } from "../lib/api";
import { useLoad } from "../lib/useLoad";
import { LoadError } from "./LoadError";

// A choice is "<owner>/<repo>#<milestone number>"; a repository name never holds a "#".
const SEPARATOR = "#";

/** The milestone picked, and the repository it belongs to. */
export interface ChosenMilestone {
  owner: string;
  repo: string;
  number: number;
}

function chosen(choice: string): ChosenMilestone {
  const [fullName = "", number = ""] = choice.split(SEPARATOR);
  const [owner = "", repo = ""] = fullName.split("/");
  return { owner, repo, number: Number(number) };
}

export function MilestoneChoice({
  client,
  teamId,
  label,
  emptyText,
  messages,
  onSignedOut,
  children,
}: {
  client: DashboardClient;
  teamId: string;
  /** The select's accessible name, such as "Milestone of the stories". */
  label: string;
  /** What to say when the team's repositories have no open milestone. */
  emptyText: string;
  messages: { forbidden: string };
  onSignedOut: () => void;
  /** What to show for the milestone picked; shown again from scratch when the pick changes. */
  children: (milestone: ChosenMilestone) => ReactNode;
}) {
  const load = useCallback(
    (signal: AbortSignal) => client.getPlanningSessionOptions(teamId, signal),
    [client, teamId],
  );
  const { state, reload } = useLoad(load, onSignedOut);
  const [choice, setChoice] = useState("");

  return (
    <>
      {state.kind === "loading" && <p className="muted card-body">Loading the milestones…</p>}
      <LoadError state={state} messages={messages} onRetry={reload} />
      {state.kind === "ok" && (
        <MilestonePicker
          repositories={state.data.repositories}
          select={{ label, value: choice, onPick: setChoice }}
          emptyText={emptyText}
          onRetry={reload}
        />
      )}
      {choice !== "" && <Fragment key={choice}>{children(chosen(choice))}</Fragment>}
    </>
  );
}

interface SelectProps {
  label: string;
  value: string;
  onPick: (value: string) => void;
}

/** The milestones to pick from, after saying which repositories GitHub couldn't be read for. */
function MilestonePicker({
  repositories,
  select,
  emptyText,
  onRetry,
}: {
  repositories: PlanningSessionRepositoryOptions[];
  select: SelectProps;
  emptyText: string;
  onRetry: () => void;
}) {
  if (repositories.length === 0) {
    return <p className="muted card-body">This team has no repository linked yet.</p>;
  }
  const failed = repositories.filter((repository) => repository.status === "failed");
  const listed = repositories.filter((repository) => repository.milestones.length > 0);
  return (
    <div className="card-body">
      {failed.map((repository) => (
        <p key={repository.full_name} className="error" role="alert">
          NikolAI couldn't read the milestones of {repository.full_name} from GitHub.
        </p>
      ))}
      {failed.length > 0 && (
        <button className="button small" onClick={onRetry}>
          Try again
        </button>
      )}
      {failed.length === 0 && listed.length === 0 && <p className="muted">{emptyText}</p>}
      {listed.length > 0 && <MilestoneSelect repositories={listed} {...select} />}
    </div>
  );
}

function MilestoneSelect({
  repositories,
  label,
  value,
  onPick,
}: SelectProps & { repositories: PlanningSessionRepositoryOptions[] }) {
  return (
    <label>
      Milestone{" "}
      <select
        aria-label={label}
        value={value}
        onChange={(event) => {
          onPick(event.target.value);
        }}
      >
        <option value="">Choose a milestone</option>
        {repositories.map((repository) => (
          <optgroup key={repository.full_name} label={repository.full_name}>
            {repository.milestones.map((milestone) => (
              <option
                key={milestone.number}
                value={`${repository.full_name}${SEPARATOR}${String(milestone.number)}`}
              >
                #{milestone.number} {milestone.title}
              </option>
            ))}
          </optgroup>
        ))}
      </select>
    </label>
  );
}
