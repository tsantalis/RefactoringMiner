// AI contribution: 50%
/**
 * A team's planning page (US-19.1, spec #234): Brainstorm, Planning sessions, Availability and
 * Burndown. Students on the team plan here; staff and granted stakeholders read it with every
 * control off (`can_plan` is false). The Brainstorm section loads its own list and Availability
 * is US-19.2; later stories fill the others.
 */

import { useCallback, useEffect, useRef, type ReactNode } from "react";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import { browserTimeZone } from "../lib/availability";
import { useLoad } from "../lib/useLoad";
import { AvailabilitySection } from "./AvailabilitySection";
import { BrainstormSection } from "./BrainstormSection";
import { LoadError } from "./LoadError";

// An unknown team is 403 too (the access check runs first), so there's no 404 message.
const MESSAGES = { forbidden: "You don't have access to this team's planning." };

/** A section a later story fills: its title, and what it says until then. */
type EmptySection = readonly [title: string, empty: string];

/** The sections later stories fill, either side of Availability, and what each says until then. */
const BEFORE_AVAILABILITY: readonly EmptySection[] = [
  ["Planning sessions", "No planning sessions yet."],
];
const AFTER_AVAILABILITY: readonly EmptySection[] = [["Burndown", "No burndown yet."]];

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
          onSignedOut={onSignedOut}
          availability={
            <AvailabilitySection
              client={client}
              teamId={teamId}
              viewerId={viewerId}
              timeZone={timeZone}
              canPlan={state.data.can_plan}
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
  onSignedOut,
  availability,
}: {
  client: DashboardClient;
  teamId: string;
  canPlan: boolean;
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
      <EmptySections sections={BEFORE_AVAILABILITY} />
      {availability}
      <EmptySections sections={AFTER_AVAILABILITY} />
    </>
  );
}

function EmptySections({ sections }: { sections: readonly EmptySection[] }) {
  return sections.map(([title, empty]) => (
    <Card key={title} title={<h3>{title}</h3>}>
      <p className="muted card-body">{empty}</p>
    </Card>
  ));
}
