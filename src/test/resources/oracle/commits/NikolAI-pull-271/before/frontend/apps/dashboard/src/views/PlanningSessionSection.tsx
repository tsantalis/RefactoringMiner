// AI contribution: 50%
/**
 * The planning page's Planning sessions section (US-21.1, #246). A student picks a milestone and
 * the brainstorm issues it covers, then answers the round NikolAI writes. Staff and stakeholders
 * read the same rounds, with every control off.
 */

import { useCallback, useState } from "react";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import {
  PLANNING_MESSAGES,
  acceptResult,
  planningSessionRound,
  planningSessionStart,
  usePlanningSessionPoll,
  type Active,
  type Choice,
} from "../lib/planningSession";
import { useLoad } from "../lib/useLoad";
import { LoadError } from "./LoadError";
import { PlanningSessionOptionsList } from "./PlanningSessionOptions";
import { ActivePlanningSession } from "./PlanningSessionRound";

type Props = {
  client: DashboardClient;
  teamId: string;
  canPlan: boolean;
  onSignedOut: () => void;
};

export function PlanningSessionSection({ client, teamId, canPlan, onSignedOut }: Props) {
  const load = useCallback(
    (signal: AbortSignal) => client.getPlanningSessionOptions(teamId, signal),
    [client, teamId],
  );
  const { state, reload } = useLoad(load, onSignedOut);
  const [active, setActive] = useState<Active | null>(null);
  const [choices, setChoices] = useState<Record<string, Choice>>({});
  const [problem, setProblem] = useState<string | null>(null);
  const accept = acceptResult({ setActive, setProblem, onSignedOut, reloadOptions: reload });
  usePlanningSessionPoll({ client, active, setActive, onSignedOut });
  const { begin, openTaken } = planningSessionStart({ client, choices, accept });
  const { answer, retry } = planningSessionRound({ client, active, accept });

  return (
    <Card title={<h3>Planning sessions</h3>}>
      {state.kind === "loading" && <p className="muted card-body">Loading planning sessions…</p>}
      <LoadError state={state} messages={PLANNING_MESSAGES} onRetry={reload} />
      {problem !== null && (
        <p className="error" role="alert">
          {problem}
        </p>
      )}
      {state.kind === "ok" && active === null && (
        <PlanningSessionOptionsList
          options={state.data}
          canPlan={canPlan}
          choices={choices}
          onChoice={(fullName, choice) => {
            setChoices((current) => ({ ...current, [fullName]: choice }));
          }}
          onStart={begin}
          onOpen={openTaken}
        />
      )}
      {state.kind === "ok" && active !== null && (
        <ActivePlanningSession
          active={active}
          canPlan={canPlan}
          onAnswers={answer}
          onRetry={retry}
          onBack={() => {
            setActive(null);
          }}
        />
      )}
    </Card>
  );
}
