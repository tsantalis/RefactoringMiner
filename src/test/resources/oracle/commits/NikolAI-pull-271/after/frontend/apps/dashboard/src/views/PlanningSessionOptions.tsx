// AI contribution: 50%
/**
 * The planning sessions a team already has and the options a new one starts from (US-21, #246/#247):
 * a teammate opens, takes over or abandons a planning session here, then picks a milestone and the
 * brainstorm issues it covers. An issue held by another planning session names it instead of a checkbox;
 * staff and granted stakeholders read everything but cannot change it.
 */

import type {
  PlanningIssue,
  PlanningSessionOptions,
  PlanningSessionRepositoryOptions,
  PlanningSessionSummary,
} from "@nikolai/api-client";
import type { Choice } from "../lib/planningSession";
import {
  isAbandonedPlanningSession,
  planningSessionStatusLabel,
  shortId,
} from "../lib/planningSession";
import { SharingControls } from "./PlanningSessionRound";

type OptionsListProps = {
  options: PlanningSessionOptions;
  canPlan: boolean;
  viewerId: string;
  choices: Record<string, Choice>;
  onChoice: (fullName: string, choice: Choice) => void;
  onStart: (repository: PlanningSessionRepositoryOptions) => void;
  onOpen: (fullName: string, planningSessionId: string) => void;
  onTakeOver: (fullName: string, planningSessionId: string) => void;
  onAbandon: (fullName: string, planningSessionId: string) => void;
};

type RepositoryPlannersProps = Pick<
  OptionsListProps,
  "canPlan" | "choices" | "onChoice" | "onStart" | "onOpen"
> & {
  repositories: PlanningSessionRepositoryOptions[];
  hasProjectRequirements: boolean;
};

function RepositoryPlanners({
  repositories,
  hasProjectRequirements,
  canPlan,
  choices,
  onChoice,
  onStart,
  onOpen,
}: RepositoryPlannersProps) {
  return (
    <>
      {repositories.map((repository) => (
        <RepositoryPlanner
          key={repository.full_name}
          repository={repository}
          canPlan={canPlan}
          hasProjectRequirements={hasProjectRequirements}
          choice={choices[repository.full_name]}
          onChoice={(choice) => {
            onChoice(repository.full_name, choice);
          }}
          onStart={onStart}
          onOpen={onOpen}
        />
      ))}
    </>
  );
}

export function PlanningSessionOptionsList({
  options,
  canPlan,
  viewerId,
  choices,
  onChoice,
  onStart,
  onOpen,
  onTakeOver,
  onAbandon,
}: OptionsListProps) {
  if (options.repositories.length === 0 && options.planning_sessions.length === 0) {
    return <p className="muted card-body">This team has no repository linked yet.</p>;
  }
  return (
    <>
      <PlanningSessionList
        planningSessions={options.planning_sessions}
        canPlan={canPlan}
        viewerId={viewerId}
        onOpen={onOpen}
        onTakeOver={onTakeOver}
        onAbandon={onAbandon}
      />
      <RepositoryPlanners
        repositories={options.repositories}
        hasProjectRequirements={options.has_project_requirements}
        canPlan={canPlan}
        choices={choices}
        onChoice={onChoice}
        onStart={onStart}
        onOpen={onOpen}
      />
    </>
  );
}

type PlanningSessionActions = {
  canPlan: boolean;
  viewerId: string;
  onOpen: (fullName: string, planningSessionId: string) => void;
  onTakeOver: (fullName: string, planningSessionId: string) => void;
  onAbandon: (fullName: string, planningSessionId: string) => void;
};

function PlanningSessionList({
  planningSessions,
  ...actions
}: { planningSessions: PlanningSessionSummary[] } & PlanningSessionActions) {
  if (planningSessions.length === 0) return null;
  return (
    <div className="card-body">
      <h4>Saved planning sessions</h4>
      <ul>
        {planningSessions.map((planningSession) => (
          <PlanningSessionRow
            key={planningSession.planning_session_id}
            planningSession={planningSession}
            {...actions}
          />
        ))}
      </ul>
    </div>
  );
}

function PlanningSessionRow({
  planningSession,
  canPlan,
  viewerId,
  onOpen,
  onTakeOver,
  onAbandon,
}: { planningSession: PlanningSessionSummary } & PlanningSessionActions) {
  const { planning_session_id: id, repository, milestone, driver, status } = planningSession;
  return (
    <li>
      <span>
        #{milestone.number} {milestone.title} · {repository} · Driven by {driver.login} ·{" "}
        {planningSessionStatusLabel(status)}
      </span>{" "}
      <button
        className="button small"
        onClick={() => {
          onOpen(repository, id);
        }}
      >
        Open planning session {shortId(id)}
      </button>
      {canPlan && !isAbandonedPlanningSession(status) && (
        <SharingControls
          id={shortId(id)}
          viewerId={viewerId}
          driverId={driver.id}
          onTakeOver={() => {
            onTakeOver(repository, id);
          }}
          onAbandon={() => {
            onAbandon(repository, id);
          }}
        />
      )}
    </li>
  );
}

type PlannerProps = {
  repository: PlanningSessionRepositoryOptions;
  canPlan: boolean;
  hasProjectRequirements: boolean;
  choice: Choice | undefined;
  onChoice: (choice: Choice) => void;
  onStart: (repository: PlanningSessionRepositoryOptions) => void;
  onOpen: (fullName: string, planningSessionId: string) => void;
};

function RepositoryPlanner({
  repository,
  canPlan,
  hasProjectRequirements,
  choice,
  onChoice,
  onStart,
  onOpen,
}: PlannerProps) {
  const { full_name: fullName, status, milestones, brainstorm_issues: issues } = repository;
  const milestone = choice?.milestone ?? "";
  const picked = choice?.issues ?? [];
  return (
    <div className="card-body">
      <h4>{fullName}</h4>
      <RepositoryNotice status={status} milestones={milestones.length} issues={issues.length} />
      <PlannerChoices
        fullName={fullName}
        milestones={milestones}
        issues={issues}
        milestone={milestone}
        picked={picked}
        canPlan={canPlan}
        onChoice={onChoice}
        onOpen={onOpen}
      />
      {repository.more && (
        <a href={repository.all_url} target="_blank" rel="noreferrer">
          See all open brainstorm issues on GitHub
        </a>
      )}
      {!hasProjectRequirements && (
        <p className="muted">
          This course has no project requirements yet, so the questions can't check the plan against
          them.
        </p>
      )}
      <StartButton
        canPlan={canPlan}
        hasOptions={milestones.length > 0 && issues.length > 0}
        ready={milestone !== "" && picked.length > 0}
        onStart={() => {
          onStart(repository);
        }}
      />
    </div>
  );
}

type ChoicesProps = {
  fullName: string;
  milestones: { number: number; title: string }[];
  issues: PlanningIssue[];
  milestone: string;
  picked: string[];
  canPlan: boolean;
  onChoice: (choice: Choice) => void;
  onOpen: (fullName: string, planningSessionId: string) => void;
};

function PlannerChoices({
  fullName,
  milestones,
  issues,
  milestone,
  picked,
  canPlan,
  onChoice,
  onOpen,
}: ChoicesProps) {
  return (
    <>
      <MilestoneSelect
        fullName={fullName}
        milestones={milestones}
        value={milestone}
        canPlan={canPlan}
        onSelect={(value) => {
          onChoice({ milestone: value, issues: picked });
        }}
      />
      <IssueList
        issues={issues}
        fullName={fullName}
        picked={picked}
        canPlan={canPlan}
        onPick={(issue, checked) => {
          const number = String(issue.number);
          onChoice({
            milestone,
            issues: checked ? [...picked, number] : picked.filter((item) => item !== number),
          });
        }}
        onOpen={onOpen}
      />
    </>
  );
}

function RepositoryNotice({
  status,
  milestones,
  issues,
}: {
  status: "listed" | "failed";
  milestones: number;
  issues: number;
}) {
  return (
    <>
      {status === "failed" && (
        <p className="error" role="alert">
          NikolAI couldn't read this repository's milestones from GitHub. Try again later.
        </p>
      )}
      {status === "listed" && milestones === 0 && (
        <p className="muted">There is no open milestone to plan from.</p>
      )}
      {status === "listed" && issues === 0 && (
        <p className="muted">There is no open brainstorm issue to cover.</p>
      )}
    </>
  );
}

function StartButton({
  canPlan,
  hasOptions,
  ready,
  onStart,
}: {
  canPlan: boolean;
  hasOptions: boolean;
  ready: boolean;
  onStart: () => void;
}) {
  if (!canPlan || !hasOptions) return null;
  return (
    <button className="button" disabled={!ready} onClick={onStart}>
      Start planning session
    </button>
  );
}

function MilestoneSelect({
  fullName,
  milestones,
  value,
  canPlan,
  onSelect,
}: {
  fullName: string;
  milestones: { number: number; title: string }[];
  value: string;
  canPlan: boolean;
  onSelect: (value: string) => void;
}) {
  if (milestones.length === 0) return null;
  return (
    <label>
      Milestone{" "}
      <select
        aria-label={`Milestone for ${fullName}`}
        value={value}
        disabled={!canPlan}
        onChange={(event) => {
          onSelect(event.target.value);
        }}
      >
        <option value="">Choose a milestone</option>
        {milestones.map((item) => (
          <option key={item.number} value={String(item.number)}>
            #{item.number} {item.title}
          </option>
        ))}
      </select>
    </label>
  );
}

function IssueList({
  issues,
  fullName,
  picked,
  canPlan,
  onPick,
  onOpen,
}: {
  issues: PlanningIssue[];
  fullName: string;
  picked: string[];
  canPlan: boolean;
  onPick: (issue: PlanningIssue, checked: boolean) => void;
  onOpen: (fullName: string, planningSessionId: string) => void;
}) {
  return (
    <ul>
      {issues.map((issue) => {
        const held = issue.planning_session_id;
        return (
          <li key={issue.number}>
            {held !== null && held !== undefined ? (
              <HeldIssue issue={issue} fullName={fullName} held={held} onOpen={onOpen} />
            ) : (
              <IssueCheckbox
                issue={issue}
                checked={picked.includes(String(issue.number))}
                canPlan={canPlan}
                onPick={onPick}
              />
            )}
          </li>
        );
      })}
    </ul>
  );
}

function HeldIssue({
  issue,
  fullName,
  held,
  onOpen,
}: {
  issue: PlanningIssue;
  fullName: string;
  held: string;
  onOpen: (fullName: string, planningSessionId: string) => void;
}) {
  return (
    <>
      <span>
        #{issue.number} {issue.title} — in planning session {shortId(held)}
      </span>{" "}
      <button
        className="button small"
        onClick={() => {
          onOpen(fullName, held);
        }}
      >
        Open planning session {shortId(held)}
      </button>
    </>
  );
}

function IssueCheckbox({
  issue,
  checked,
  canPlan,
  onPick,
}: {
  issue: PlanningIssue;
  checked: boolean;
  canPlan: boolean;
  onPick: (issue: PlanningIssue, checked: boolean) => void;
}) {
  return (
    <label>
      <input
        type="checkbox"
        checked={checked}
        disabled={!canPlan}
        onChange={(event) => {
          onPick(issue, event.target.checked);
        }}
      />
      #{issue.number} {issue.title}
    </label>
  );
}
