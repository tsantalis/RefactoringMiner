// AI contribution: 50%
/**
 * The planning page's User stories card (#252, US-23): pick one of the team's open milestones to
 * list its user stories with their estimates, and "Fill in" the ones a story left empty. The
 * milestones come from the planning session options. It loads on its own, so a slow GitHub never
 * hides the rest of the page; staff read the same list with every button off.
 */

import { useCallback, useState } from "react";
import type {
  MilestoneStories,
  PlanningSessionRepositoryOptions,
  StoryEstimatesView,
} from "@nikolai/api-client";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import { useLoad } from "../lib/useLoad";
import { FillInStory } from "./FillInStory";
import { LoadError } from "./LoadError";

const MESSAGES = { forbidden: "You don't have access to this team's user stories." };
// A choice is "<owner>/<repo>#<milestone number>"; a repository name never holds a "#".
const SEPARATOR = "#";

export function FillInSection({
  client,
  teamId,
  canPlan,
  onSignedOut,
}: {
  client: DashboardClient;
  teamId: string;
  canPlan: boolean;
  onSignedOut: () => void;
}) {
  const load = useCallback(
    (signal: AbortSignal) => client.getPlanningSessionOptions(teamId, signal),
    [client, teamId],
  );
  const { state, reload } = useLoad(load, onSignedOut);
  const [choice, setChoice] = useState("");
  const [fullName = "", number = ""] = choice.split(SEPARATOR);

  return (
    <Card title={<h3>User stories</h3>}>
      <p className="muted card-body">
        "Fill in" suggests story points, priority, risk and ideal times for the fields a story left
        empty. You edit them, and NikolAI writes only what you confirm, never over a value already
        there.
      </p>
      {state.kind === "loading" && <p className="muted card-body">Loading the milestones…</p>}
      <LoadError state={state} messages={MESSAGES} onRetry={reload} />
      {state.kind === "ok" && (
        <MilestonePicker
          repositories={state.data.repositories}
          value={choice}
          onPick={setChoice}
          onRetry={reload}
        />
      )}
      {choice !== "" && (
        <MilestoneStoryList
          key={choice}
          client={client}
          fullName={fullName}
          milestone={Number(number)}
          canPlan={canPlan}
          onSignedOut={onSignedOut}
        />
      )}
    </Card>
  );
}

/** The milestones to pick from, after saying which repositories GitHub couldn't be read for. */
function MilestonePicker({
  repositories,
  value,
  onPick,
  onRetry,
}: {
  repositories: PlanningSessionRepositoryOptions[];
  value: string;
  onPick: (value: string) => void;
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
      {failed.length === 0 && listed.length === 0 && (
        <p className="muted">There is no open milestone to list stories from.</p>
      )}
      {listed.length > 0 && <MilestoneSelect repositories={listed} value={value} onPick={onPick} />}
    </div>
  );
}

function MilestoneSelect({
  repositories,
  value,
  onPick,
}: {
  repositories: PlanningSessionRepositoryOptions[];
  value: string;
  onPick: (value: string) => void;
}) {
  return (
    <label>
      Milestone{" "}
      <select
        aria-label="Milestone of the stories"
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

interface ListProps {
  client: DashboardClient;
  fullName: string;
  milestone: number;
  canPlan: boolean;
  onSignedOut: () => void;
}

function MilestoneStoryList({ client, fullName, milestone, canPlan, onSignedOut }: ListProps) {
  const [owner = "", repo = ""] = fullName.split("/");
  const load = useCallback(
    (signal: AbortSignal) => client.getMilestoneStories(owner, repo, milestone, signal),
    [client, owner, repo, milestone],
  );
  const { state, reload, setLoaded } = useLoad(load, onSignedOut);
  const replace = useCallback(
    (story: StoryEstimatesView) => {
      setLoaded((current) => (current.kind === "ok" ? withStory(current, story) : current));
    },
    [setLoaded],
  );

  return (
    <div className="card-body">
      {state.kind === "loading" && <p className="muted">Loading the user stories…</p>}
      <LoadError state={state} messages={MESSAGES} onRetry={reload} />
      {state.kind === "ok" && state.data.stories.length === 0 && (
        <p className="muted">No user stories on this milestone yet.</p>
      )}
      {state.kind === "ok" && state.data.stories.length > 0 && (
        <ul className="fill-in-stories">
          {state.data.stories.map((story) => (
            <FillInStory
              key={story.number}
              client={client}
              repository={[owner, repo]}
              story={story}
              canPlan={canPlan}
              onSignedOut={onSignedOut}
              onChange={replace}
              onReload={reload}
            />
          ))}
        </ul>
      )}
    </div>
  );
}

/** The loaded list with one story replaced by the server's newer view of it. */
function withStory(
  loaded: { kind: "ok"; data: MilestoneStories },
  story: StoryEstimatesView,
): { kind: "ok"; data: MilestoneStories } {
  const stories = loaded.data.stories.map((each) => (each.number === story.number ? story : each));
  return { ...loaded, data: { stories } };
}
