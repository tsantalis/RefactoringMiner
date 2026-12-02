// AI contribution: 50%
/**
 * The planning page's User stories card (#252, US-23): pick one of the team's open milestones to
 * list its user stories with their estimates, and "Fill in" the ones a story left empty. The
 * milestones come from the planning session options (`MilestoneChoice`); staff read the same list
 * with every button off.
 */

import { useCallback } from "react";
import type { MilestoneStories, StoryEstimatesView } from "@nikolai/api-client";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import { useLoad } from "../lib/useLoad";
import { FillInStory } from "./FillInStory";
import { LoadError } from "./LoadError";
import { MilestoneChoice, type ChosenMilestone } from "./MilestoneChoice";

const MESSAGES = { forbidden: "You don't have access to this team's user stories." };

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
  return (
    <Card title={<h3>User stories</h3>}>
      <p className="muted card-body">
        "Fill in" suggests story points, priority, risk and ideal times for the fields a story left
        empty. You edit them, and NikolAI writes only what you confirm, never over a value already
        there.
      </p>
      <MilestoneChoice
        client={client}
        teamId={teamId}
        label="Milestone of the stories"
        emptyText="There is no open milestone to list stories from."
        messages={MESSAGES}
        onSignedOut={onSignedOut}
      >
        {(milestone) => (
          <MilestoneStoryList
            client={client}
            milestone={milestone}
            canPlan={canPlan}
            onSignedOut={onSignedOut}
          />
        )}
      </MilestoneChoice>
    </Card>
  );
}

interface ListProps {
  client: DashboardClient;
  milestone: ChosenMilestone;
  canPlan: boolean;
  onSignedOut: () => void;
}

function MilestoneStoryList({ client, milestone, canPlan, onSignedOut }: ListProps) {
  const { owner, repo, number } = milestone;
  const load = useCallback(
    (signal: AbortSignal) => client.milestones.stories(owner, repo, number, signal),
    [client, owner, repo, number],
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
