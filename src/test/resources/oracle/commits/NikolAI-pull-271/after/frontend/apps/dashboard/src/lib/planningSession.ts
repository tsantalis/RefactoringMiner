// AI contribution: 50%
/**
 * What the planning page needs around a planning session (US-21, #246/#247): one shape for the
 * active planning session, one way to read a round while a model writes it, and one way to apply
 * each write result. Views stay small; the client is the only thing that talks to the API.
 */

import { useEffect, useState, type Dispatch, type SetStateAction } from "react";
import type {
  AnswerInput,
  PlanningSessionRepositoryOptions,
  PlanningSessionStatus,
  PlanningSessionView,
} from "@nikolai/api-client";
import { actionErrorMessage, type ActionMessages } from "./actionErrors";
import type { ApiResult, DashboardClient } from "./api";

/** A model writes for seconds; students see the round appear without refreshing the page. */
const POLL_MS = 1_500;

export const PLANNING_MESSAGES: ActionMessages = {
  forbidden: "You don't have access to this team's planning sessions.",
};

/** The planning session a student is in, with its repository for follow-up calls. */
export type Active = { owner: string; repo: string; view: PlanningSessionView };
export type PlanningSessionTarget = { owner: string; repo: string; planningSessionId: string };
export type Choice = { milestone: string; issues: string[] };
type ActiveSetter = Dispatch<SetStateAction<Active | null>>;
export type Accept = (owner: string, repo: string, result: ApiResult<PlanningSessionView>) => void;

const STATUS_LABELS: Record<PlanningSessionStatus, string> = {
  interviewing: "Interviewing",
  writing_spec: "Writing spec",
  spec_draft: "Spec draft",
  spec_published: "Spec published",
  tickets_draft: "Tickets draft",
  tickets_created: "Tickets created",
  abandoned: "Abandoned",
};

/** The state shown in both the planning sessions list and an open planning session. */
export function planningSessionStatusLabel(status: PlanningSessionStatus): string {
  return STATUS_LABELS[status];
}

/** An abandoned planning session is finished: neither list can offer to change it. */
export function isAbandonedPlanningSession(status: PlanningSessionStatus): boolean {
  return status === "abandoned";
}

function splitRepository(fullName: string): [string, string] | null {
  const parts = fullName.split("/", 2);
  const owner = parts[0];
  const repo = parts[1];
  return owner !== undefined && owner !== "" && repo !== undefined && repo !== ""
    ? [owner, repo]
    : null;
}

export function shortId(id: string): string {
  return id.slice(0, 8);
}

/** A repository name from the planning sessions list becomes the repository path the API needs. */
export function planningTarget(
  fullName: string,
  planningSessionId: string,
): PlanningSessionTarget | null {
  const location = splitRepository(fullName);
  return location === null ? null : { owner: location[0], repo: location[1], planningSessionId };
}

function explain(result: Exclude<ApiResult<unknown>, { kind: "ok" | "signed-out" }>): string {
  if (result.kind === "conflict") {
    if (result.code === "brainstorm_issue_taken") {
      return "That brainstorm issue is already in a planning session. Open it from the list below.";
    }
    if (result.code === "round_not_answerable") return "That round can't be answered any more.";
    if (result.code === "round_not_retryable") return "That round can't be retried any more.";
    if (result.code === "round_not_answered") {
      return "Answer every question before asking for another round.";
    }
    if (result.code === "interview_finished") return "This interview has no questions left.";
    if (result.code === "planning_session_abandoned") {
      return "That planning session was abandoned. Open another one from the list.";
    }
  }
  return actionErrorMessage(result, PLANNING_MESSAGES);
}

/** Apply a planning session write: a new view replaces the old one; a failure stays on screen. */
export function acceptResult({
  setActive,
  setProblem,
  onSignedOut,
  reloadOptions,
}: {
  setActive: ActiveSetter;
  setProblem: Dispatch<SetStateAction<string | null>>;
  onSignedOut: () => void;
  reloadOptions: () => void;
}): Accept {
  return (owner, repo, result) => {
    if (result.kind === "signed-out") {
      onSignedOut();
    } else if (result.kind === "ok") {
      setActive({ owner, repo, view: result.data });
      setProblem(null);
      // A write can change the list's state, driver or claims; refresh it before the user goes back.
      reloadOptions();
    } else {
      setProblem(explain(result));
      // The message points to the list: refresh it so the taken issue shows its planning session.
      if (result.kind === "conflict" && result.code === "brainstorm_issue_taken") reloadOptions();
    }
  };
}

function send(
  call: Promise<ApiResult<PlanningSessionView>>,
  owner: string,
  repo: string,
  accept: Accept,
): void {
  void call.then((result) => {
    accept(owner, repo, result);
  });
}

type ActivePoint = {
  owner: string;
  repo: string;
  planningSessionId: string;
  number: number;
};

function activePoint(active: Active | null): ActivePoint | null {
  if (active === null) return null;
  const { owner, repo, view } = active;
  return { owner, repo, planningSessionId: view.planning_session_id, number: view.round.number };
}

/** Read a running round until it settles; a failed read leaves the next poll to try again. */
export function usePlanningSessionPoll({
  client,
  active,
  setActive,
  onSignedOut,
}: {
  client: DashboardClient;
  active: Active | null;
  setActive: ActiveSetter;
  onSignedOut: () => void;
}): void {
  // A failed read leaves the round running, so bumping this schedules another read.
  const [tick, setTick] = useState(0);
  useEffect(() => {
    if (active === null || active.view.round.status !== "running") return;
    const { owner, repo, view } = active;
    let cancelled = false;
    const retry = () => {
      if (!cancelled) setTick((current) => current + 1);
    };
    const timer = window.setTimeout(() => {
      void client
        .getPlanningSession(owner, repo, view.planning_session_id)
        .then((result) => {
          if (cancelled) return;
          if (result.kind !== "ok") {
            if (result.kind === "signed-out") onSignedOut();
            else retry();
            return;
          }
          setActive((current) =>
            current?.view.planning_session_id === result.data.planning_session_id
              ? { ...current, view: result.data }
              : current,
          );
        })
        .catch(retry);
    }, POLL_MS);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [active, client, onSignedOut, setActive, tick]);
}

/** Starting (or resuming) a planning session from a repository's options. */
export function planningSessionStart({
  client,
  choices,
  accept,
}: {
  client: DashboardClient;
  choices: Record<string, Choice>;
  accept: Accept;
}): {
  begin: (repository: PlanningSessionRepositoryOptions) => void;
  openTaken: (fullName: string, planningSessionId: string) => void;
} {
  function begin(repository: PlanningSessionRepositoryOptions) {
    const location = splitRepository(repository.full_name);
    const choice = choices[repository.full_name];
    const milestone = Number(choice?.milestone);
    const numbers = (choice?.issues ?? []).map(Number);
    if (location === null || !Number.isInteger(milestone) || milestone < 1) return;
    if (numbers.length === 0 || numbers.some((n) => !Number.isInteger(n) || n < 1)) return;
    send(
      client.startPlanningSession(location[0], location[1], {
        milestone_number: milestone,
        brainstorm_issue_numbers: numbers,
      }),
      location[0],
      location[1],
      accept,
    );
  }

  function openTaken(fullName: string, planningSessionId: string) {
    const location = splitRepository(fullName);
    if (location === null) return;
    send(
      client.getPlanningSession(location[0], location[1], planningSessionId),
      location[0],
      location[1],
      accept,
    );
  }

  return { begin, openTaken };
}

/** Answering a round, retrying one that couldn't be written, and asking for the next one. */
export function planningSessionRound({
  client,
  active,
  accept,
}: {
  client: DashboardClient;
  active: Active | null;
  accept: Accept;
}): {
  answer: (answers: AnswerInput[]) => void;
  retry: () => void;
  next: () => void;
} {
  function sendTo(call: (point: ActivePoint) => Promise<ApiResult<PlanningSessionView>>) {
    const point = activePoint(active);
    if (point === null) return;
    send(call(point), point.owner, point.repo, accept);
  }

  function answer(answers: AnswerInput[]) {
    if (answers.length === 0) return;
    sendTo((point) =>
      client.answerPlanningRound(point.owner, point.repo, point.planningSessionId, point.number, {
        answers,
      }),
    );
  }

  function retry() {
    sendTo((point) =>
      client.retryPlanningRound(point.owner, point.repo, point.planningSessionId, point.number),
    );
  }

  function next() {
    sendTo((point) => client.nextPlanningRound(point.owner, point.repo, point.planningSessionId));
  }

  return { answer, retry, next };
}

/** Taking over or abandoning a planning session from the list or from the open one. */
export function planningSessionSharing({
  client,
  active,
  accept,
}: {
  client: DashboardClient;
  active: Active | null;
  accept: Accept;
}): {
  takeOver: (target?: PlanningSessionTarget) => void;
  abandon: (target?: PlanningSessionTarget) => void;
} {
  function targetFor(target: PlanningSessionTarget | undefined): PlanningSessionTarget | null {
    if (target !== undefined) return target;
    if (active === null) return null;
    return {
      owner: active.owner,
      repo: active.repo,
      planningSessionId: active.view.planning_session_id,
    };
  }

  function takeOver(target?: PlanningSessionTarget) {
    const point = targetFor(target);
    if (point === null) return;
    send(
      client.takeOverPlanningSession(point.owner, point.repo, point.planningSessionId),
      point.owner,
      point.repo,
      accept,
    );
  }

  function abandon(target?: PlanningSessionTarget) {
    const point = targetFor(target);
    if (point === null) return;
    send(
      client.abandonPlanningSession(point.owner, point.repo, point.planningSessionId),
      point.owner,
      point.repo,
      accept,
    );
  }

  return { takeOver, abandon };
}
