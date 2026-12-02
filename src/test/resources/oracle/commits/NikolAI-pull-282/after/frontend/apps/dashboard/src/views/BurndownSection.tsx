// AI contribution: 50%
/**
 * The planning page's Burndown card (#254, US-24): pick one of the team's open milestones to see
 * its open story points per day against the ideal line. NikolAI records the points once a day by
 * itself, so there is nothing to press: students and staff read the same chart.
 */

import { useCallback } from "react";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import { useLoad } from "../lib/useLoad";
import { BurndownChart } from "./BurndownChart";
import { LoadError } from "./LoadError";
import { MilestoneChoice, type ChosenMilestone } from "./MilestoneChoice";

const MESSAGES = { forbidden: "You don't have access to this team's burndown." };

export function BurndownSection({
  client,
  teamId,
  onSignedOut,
}: {
  client: DashboardClient;
  teamId: string;
  onSignedOut: () => void;
}) {
  return (
    <Card title={<h3>Burndown</h3>}>
      <p className="muted card-body">
        Open story points per day against an ideal line from the milestone's start to its due date.
        NikolAI records them once a day; stories added later show as a jump in scope.
      </p>
      <MilestoneChoice
        client={client}
        teamId={teamId}
        label="Milestone of the burndown"
        emptyText="There is no open milestone to chart."
        messages={MESSAGES}
        onSignedOut={onSignedOut}
      >
        {(milestone) => (
          <MilestoneBurndown client={client} milestone={milestone} onSignedOut={onSignedOut} />
        )}
      </MilestoneChoice>
    </Card>
  );
}

function MilestoneBurndown({
  client,
  milestone,
  onSignedOut,
}: {
  client: DashboardClient;
  milestone: ChosenMilestone;
  onSignedOut: () => void;
}) {
  const { owner, repo, number } = milestone;
  const load = useCallback(
    (signal: AbortSignal) => client.milestones.burndown(owner, repo, number, signal),
    [client, owner, repo, number],
  );
  const { state, reload } = useLoad(load, onSignedOut);

  return (
    <div className="card-body">
      {state.kind === "loading" && <p className="muted">Loading the burndown…</p>}
      <LoadError state={state} messages={MESSAGES} onRetry={reload} />
      {state.kind === "ok" && state.data.days.length === 0 && (
        <p className="muted">
          No burndown yet. NikolAI records this milestone's story points once a day, so the chart
          starts after the next daily snapshot.
        </p>
      )}
      {state.kind === "ok" && state.data.days.length > 0 && <BurndownChart burndown={state.data} />}
    </div>
  );
}
