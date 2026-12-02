// AI contribution: 50%
/**
 * A team's planning page (US-19.1, spec #234): Brainstorm, Planning sessions, User stories
 * (#252), Availability and Burndown. Students on the team plan here; staff and granted
 * stakeholders read it with every control off (`can_plan` is false). Brainstorm, Planning
 * sessions and User stories load their own data; Availability is US-19.2; later stories fill the
 * others.
 */

import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import { browserTimeZone } from "../lib/availability";
import { useLoad } from "../lib/useLoad";
import { AvailabilitySection } from "./AvailabilitySection";
import { BrainstormSection } from "./BrainstormSection";
import { FillInSection } from "./FillInSection";
import { LoadError } from "./LoadError";
import { PlanningSessionSection } from "./PlanningSessionSection";

// An unknown team is 403 too (the access check runs first), so there's no 404 message.
const MESSAGES = { forbidden: "You don't have access to this team's planning." };

/** Suggested assignees follow availability (#251): a saved week bumps the version, and the
 *  tickets read their suggestions again. */
function useAvailabilityVersion(): [number, () => void] {
  const [version, setVersion] = useState(0);
  const bump = useCallback(() => {
    setVersion((current) => current + 1);
  }, []);
  return [version, bump];
}

export function PlanningPage({
  client,
  teamId,
  viewerId,
  timeZone = browserTimeZone(),
  back,
  onSignedOut,
}: {
  client: DashboardClient;
  teamId: string;
  /** The signed-in user: the one member whose availability they may edit. */
  viewerId: string;
  /** The zone the availability grid is shown in; the browser's unless a test fixes it. */
  timeZone?: string;
  /** The back button's label and action; students who land here have none. */
  back: { label: string; onBack: () => void } | null;
  onSignedOut: () => void;
}) {
  const load = useCallback(
    (signal: AbortSignal) => client.getPlanning(teamId, signal),
    [client, teamId],
  );
  const { state, reload } = useLoad(load, onSignedOut);
  const [availabilityVersion, onAvailabilitySaved] = useAvailabilityVersion();
  const headingRef = useRef<HTMLHeadingElement>(null);
  const loaded = state.kind === "ok";
  useEffect(() => {
    if (loaded) headingRef.current?.focus();
  }, [loaded]);

  return (
    <div className="course-page">
      <div className="course-page-head">
        {back !== null && (
          <button className="button small" onClick={back.onBack}>
            {back.label}
          </button>
        )}
        {state.kind === "ok" && (
          <h2 ref={headingRef} tabIndex={-1}>
            {state.data.team.name} planning
          </h2>
        )}
      </div>
      {state.kind === "loading" && <p className="muted card-body">Loading the planning page…</p>}
      <LoadError state={state} messages={MESSAGES} onRetry={reload} />
      {state.kind === "ok" && (
        <PlanningSections
          client={client}
          teamId={teamId}
          canPlan={state.data.can_plan}
          viewerId={viewerId}
          availabilityVersion={availabilityVersion}
          onSignedOut={onSignedOut}
          availability={
            <AvailabilitySection
              client={client}
              teamId={teamId}
              viewerId={viewerId}
              timeZone={timeZone}
              canPlan={state.data.can_plan}
              onSaved={onAvailabilitySaved}
              onSignedOut={onSignedOut}
            />
          }
        />
      )}
    </div>
  );
}

function PlanningSections({
  client,
  teamId,
  canPlan,
  viewerId,
  availabilityVersion,
  onSignedOut,
  availability,
}: {
  client: DashboardClient;
  teamId: string;
  canPlan: boolean;
  viewerId: string;
  availabilityVersion: number;
  onSignedOut: () => void;
  availability: ReactNode;
}) {
  return (
    <>
      {!canPlan && (
        <p className="muted card-body">
          You're viewing this team's planning read-only. Only the team's students can change it.
        </p>
      )}
      <BrainstormSection client={client} teamId={teamId} onSignedOut={onSignedOut} />
      <PlanningSessionSection
        client={client}
        teamId={teamId}
        canPlan={canPlan}
        viewerId={viewerId}
        availabilityVersion={availabilityVersion}
        onSignedOut={onSignedOut}
      />
      <FillInSection client={client} teamId={teamId} canPlan={canPlan} onSignedOut={onSignedOut} />
      {availability}
      <Card title={<h3>Burndown</h3>}>
        <p className="muted card-body">No burndown yet.</p>
      </Card>
    </>
  );
}
