// AI contribution: 50%
/**
 * The planning page's Planning sessions section (US-21, #246/#247). A student opens a saved planning
 * session, takes it over or abandons it, starts a new one from a milestone and its brainstorm issues,
 * then answers the round NikolAI writes. Staff and granted stakeholders read the same planning
 * sessions with every control off.
 */

import { useCallback, useState } from "react";
import type {
  AnswerInput,
  PlanningSessionOptions,
  PlanningSessionRepositoryOptions,
} from "@nikolai/api-client";
import { Card } from "@nikolai/ui";
import type { DashboardClient } from "../lib/api";
import {
  PLANNING_MESSAGES,
  acceptResult,
  planningSessionRound,
  planningSessionSharing,
  planningSessionStart,
  planningTarget,
  usePlanningSessionPoll,
  type Accept,
  type Active,
  type Choice,
  type PlanningSessionTarget,
} from "../lib/planningSession";
import { useLoad, type Loaded } from "../lib/useLoad";
import { LoadError } from "./LoadError";
import { PlanningSessionOptionsList } from "./PlanningSessionOptions";
import { ActivePlanningSession } from "./PlanningSessionRound";

type Props = {
  client: DashboardClient;
  teamId: string;
  canPlan: boolean;
  viewerId: string;
  onSignedOut: () => void;
};

function SavedPlanningSessions({
  options,
  canPlan,
  viewerId,
  choices,
  onChoice,
  onStart,
  onOpen,
  onTakeOver,
  onAbandon,
}: {
  options: PlanningSessionOptions;
  canPlan: boolean;
  viewerId: string;
  choices: Record<string, Choice>;
  onChoice: (fullName: string, choice: Choice) => void;
  onStart: (repository: PlanningSessionRepositoryOptions) => void;
  onOpen: (fullName: string, planningSessionId: string) => void;
  onTakeOver: (fullName: string, planningSessionId: string) => void;
  onAbandon: (fullName: string, planningSessionId: string) => void;
}) {
  return (
    <PlanningSessionOptionsList
      options={options}
      canPlan={canPlan}
      viewerId={viewerId}
      choices={choices}
      onChoice={onChoice}
      onStart={onStart}
      onOpen={onOpen}
      onTakeOver={onTakeOver}
      onAbandon={onAbandon}
    />
  );
}

function OpenPlanningSession({
  active,
  canPlan,
  viewerId,
  onAnswers,
  onRetry,
  onNext,
  onTakeOver,
  onAbandon,
  onBack,
}: {
  active: Active;
  canPlan: boolean;
  viewerId: string;
  onAnswers: (answers: AnswerInput[]) => void;
  onRetry: () => void;
  onNext: () => void;
  onTakeOver: () => void;
  onAbandon: () => void;
  onBack: () => void;
}) {
  return (
    <ActivePlanningSession
      active={active}
      canPlan={canPlan}
      viewerId={viewerId}
      onAnswers={onAnswers}
      onRetry={onRetry}
      onNext={onNext}
      onTakeOver={onTakeOver}
      onAbandon={onAbandon}
      onBack={onBack}
    />
  );
}

type SectionState = {
  state: Loaded<PlanningSessionOptions>;
  active: Active | null;
  choices: Record<string, Choice>;
  problem: string | null;
  reload: () => void;
  onChoice: (fullName: string, choice: Choice) => void;
  accept: Accept;
  back: () => void;
};

function usePlanningSectionState({
  client,
  teamId,
  onSignedOut,
}: Pick<Props, "client" | "teamId" | "onSignedOut">): SectionState {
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

  function onChoice(fullName: string, choice: Choice): void {
    setChoices((current) => ({ ...current, [fullName]: choice }));
  }

  return {
    state,
    active,
    choices,
    problem,
    reload,
    onChoice,
    accept,
    back: () => {
      setActive(null);
    },
  };
}

function actOnListEntry(
  fullName: string,
  planningSessionId: string,
  action: (target: PlanningSessionTarget) => void,
): void {
  const target = planningTarget(fullName, planningSessionId);
  if (target !== null) action(target);
}

function usePlanningSectionActions({
  client,
  active,
  choices,
  onChoice,
  accept,
  back,
}: Pick<SectionState, "active" | "choices" | "onChoice" | "accept" | "back"> & {
  client: DashboardClient;
}) {
  const { begin, openTaken } = planningSessionStart({ client, choices, accept });
  const { answer, retry, next } = planningSessionRound({ client, active, accept });
  const { takeOver, abandon } = planningSessionSharing({ client, active, accept });

  function takeOverFromList(fullName: string, planningSessionId: string): void {
    actOnListEntry(fullName, planningSessionId, takeOver);
  }
  function abandonFromList(fullName: string, planningSessionId: string): void {
    actOnListEntry(fullName, planningSessionId, abandon);
  }
  function takeOverActive(): void {
    takeOver();
  }
  function abandonActive(): void {
    abandon();
  }

  return {
    onChoice,
    onStart: begin,
    onOpen: openTaken,
    onTakeOver: takeOverFromList,
    onAbandon: abandonFromList,
    onAnswers: answer,
    onRetry: retry,
    onNext: next,
    onTakeOverActive: takeOverActive,
    onAbandonActive: abandonActive,
    onBack: back,
  };
}

type SectionBodyProps = {
  section: SectionState;
  actions: ReturnType<typeof usePlanningSectionActions>;
  canPlan: boolean;
  viewerId: string;
};

function PlanningSessionBody({ section, actions, canPlan, viewerId }: SectionBodyProps) {
  return (
    <>
      {section.state.kind === "loading" && (
        <p className="muted card-body">Loading planning sessions…</p>
      )}
      <LoadError state={section.state} messages={PLANNING_MESSAGES} onRetry={section.reload} />
      {section.problem !== null && (
        <p className="error" role="alert">
          {section.problem}
        </p>
      )}
      {section.state.kind === "ok" && section.active === null && (
        <SavedPlanningSessions
          options={section.state.data}
          canPlan={canPlan}
          viewerId={viewerId}
          choices={section.choices}
          onChoice={actions.onChoice}
          onStart={actions.onStart}
          onOpen={actions.onOpen}
          onTakeOver={actions.onTakeOver}
          onAbandon={actions.onAbandon}
        />
      )}
      {section.state.kind === "ok" && section.active !== null && (
        <OpenPlanningSession
          active={section.active}
          canPlan={canPlan}
          viewerId={viewerId}
          onAnswers={actions.onAnswers}
          onRetry={actions.onRetry}
          onNext={actions.onNext}
          onTakeOver={actions.onTakeOverActive}
          onAbandon={actions.onAbandonActive}
          onBack={actions.onBack}
        />
      )}
    </>
  );
}

export function PlanningSessionSection({ client, teamId, canPlan, viewerId, onSignedOut }: Props) {
  const section = usePlanningSectionState({ client, teamId, onSignedOut });
  const actions = usePlanningSectionActions({
    client,
    active: section.active,
    choices: section.choices,
    onChoice: section.onChoice,
    accept: section.accept,
    back: section.back,
  });
  return (
    <Card title={<h3>Planning sessions</h3>}>
      <PlanningSessionBody
        section={section}
        actions={actions}
        canPlan={canPlan}
        viewerId={viewerId}
      />
    </Card>
  );
}
