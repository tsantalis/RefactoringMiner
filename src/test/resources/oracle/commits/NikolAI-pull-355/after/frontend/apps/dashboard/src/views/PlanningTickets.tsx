// AI contribution: 50%
/**
 * The proposed tickets of a planning session (#249): the button that asks NikolAI for them once
 * the spec is published, NikolAI proposing them, the reason it couldn't with a retry, and the
 * ranked review list the student renames, merges, splits and drops before saving. "Create on
 * GitHub" then creates the saved list on GitHub (#250): each story and task links to its issue,
 * and after a partial failure the ones not created yet are marked, with a retry that creates only
 * those. Staff and granted stakeholders read the list with no controls.
 */

import { useState } from "react";
import type {
  PlanningSessionView,
  PlanningTicketsView,
  TicketIssueView,
  TicketStory,
} from "@nikolai/api-client";
import type { TicketsProps } from "../lib/planningTickets";
import type { AssigneesState } from "../lib/ticketAssignees";
import { PlanningTicketStory } from "./PlanningTicketStory";
import { Thinking } from "./Thinking";
import { CapacityWarning, CreatedSuggestion } from "./TicketAssignees";
import { Workload } from "./Workload";

type Props = TicketsProps & { view: PlanningSessionView; canPlan: boolean };

function TicketsFailure({
  tickets,
  canPlan,
  onRetry,
}: {
  tickets: PlanningTicketsView;
  canPlan: boolean;
  onRetry: () => void;
}) {
  const reason = tickets.failure_reason ?? null;
  return (
    <>
      <p className="error" role="alert">
        NikolAI couldn't propose the stories{reason === null ? "." : `: ${reason}`}
      </p>
      {canPlan && (
        <button className="button" onClick={onRetry}>
          Try again
        </button>
      )}
    </>
  );
}

/** The draft's capacity warning, and why suggestions couldn't load (#251). */
function DraftAssigneeNotes({ assignees }: { assignees: AssigneesState }) {
  return (
    <>
      <CapacityWarning data={assignees.data} />
      {assignees.problem !== null && <p className="error">{assignees.problem}</p>}
    </>
  );
}

/** Saving and creating. That unsaved edits aren't in the suggestions yet (#251) is said here, below
 *  the list, so the first edit never moves the cards. */
function DraftActions({
  changed,
  suggesting,
  onSave,
  onCreate,
}: {
  changed: boolean;
  suggesting: boolean;
  onSave: () => void;
  onCreate: () => void;
}) {
  const unsaved = suggesting
    ? "Save to update the suggestions and the warning."
    : "Save your changes first.";
  return (
    <div className="step-actions">
      <button className="button large" disabled={!changed} onClick={onSave}>
        Save changes
      </button>
      <button className="button primary large" disabled={changed} onClick={onCreate}>
        Create on GitHub
      </button>
      <p className="muted">{changed ? unsaved : "Nothing is on GitHub until you create it."}</p>
    </div>
  );
}

function TicketsDraft({
  tickets,
  canPlan,
  actions,
  choices,
  assignees,
}: TicketsProps & { tickets: PlanningTicketsView; canPlan: boolean }) {
  const saved = tickets.stories;
  const [stories, setStories] = useState<TicketStory[]>(saved);
  const changed = JSON.stringify(stories) !== JSON.stringify(saved);
  // GitHub can refuse before creating anything: the list stays editable, with why it stopped.
  const failure = tickets.creation_failure ?? null;
  const suggestions = new Map((assignees.data?.stories ?? []).map((entry) => [entry.key, entry]));
  return (
    <>
      {failure !== null && <p className="error">{failure}</p>}
      <Workload stories={stories} students={choices?.assignees ?? []} assignees={assignees.data} />
      <DraftAssigneeNotes assignees={assignees} />
      <ol className="ticket-stories">
        {stories.map((story, index) => (
          <PlanningTicketStory
            key={story.key}
            stories={stories}
            index={index}
            canPlan={canPlan}
            choices={choices}
            suggestion={suggestions.get(story.key)}
            onChange={setStories}
          />
        ))}
      </ol>
      {canPlan && (
        <DraftActions
          changed={changed}
          suggesting={assignees.data !== null}
          onSave={() => {
            actions.save(stories, tickets.revision);
          }}
          onCreate={() => {
            actions.create(tickets.revision);
          }}
        />
      )}
    </>
  );
}

/** Whether creating is under way or left issues on GitHub: from then on the list is what
 *  GitHub has. */
function started(view: PlanningSessionView, tickets: PlanningTicketsView): boolean {
  return view.status === "tickets_created" || tickets.creating || tickets.issues.length > 0;
}

function IssueLink({ issue }: { issue: TicketIssueView | undefined }) {
  if (issue === undefined) return <span className="muted">Not created yet</span>;
  return (
    <a href={issue.url} target="_blank" rel="noreferrer">
      #{issue.number}
    </a>
  );
}

/** Each story and task with the issue created from it, or marked as not created yet; once all
 *  exist, each story's assignee, flag and suggestion (#251). */
function CreatedIssues({
  tickets,
  assignees,
  canPlan,
}: {
  tickets: PlanningTicketsView;
  assignees: AssigneesState | null;
  canPlan: boolean;
}) {
  const issues = new Map(tickets.issues.map((issue) => [issue.key, issue]));
  const suggestions = new Map((assignees?.data?.stories ?? []).map((entry) => [entry.key, entry]));
  return (
    <ol className="ticket-issues">
      {tickets.stories.map((story) => (
        <li key={story.key} aria-label={`Issues of ${story.name}`}>
          <strong>{story.name}</strong> <IssueLink issue={issues.get(story.key)} />
          {assignees !== null && (
            <CreatedSuggestion
              name={story.name}
              entry={suggestions.get(story.key)}
              canPlan={canPlan}
              applying={assignees.applying}
              onApply={(login) => {
                assignees.apply(story.key, login);
              }}
            />
          )}
          <ul>
            {story.tasks.map((task) => (
              <li key={task.key}>
                {task.title} <IssueLink issue={issues.get(task.key)} />
              </li>
            ))}
          </ul>
        </li>
      ))}
    </ol>
  );
}

/** The issues once "Create on GitHub" was clicked: all created, or some missing with a retry. */
function TicketsCreation({
  tickets,
  created,
  canCreate,
  canPlan,
  assignees,
  onCreate,
}: {
  tickets: PlanningTicketsView;
  created: boolean;
  canCreate: boolean;
  canPlan: boolean;
  assignees: AssigneesState;
  onCreate: () => void;
}) {
  const failure = tickets.creation_failure ?? null;
  return (
    <>
      {created && (
        <p>
          Every story and task is on GitHub. NikolAI only changes who a story goes to, with its open
          tasks that the replaced student had or nobody has, and only when you click.
        </p>
      )}
      {created && <CapacityWarning data={assignees.data} />}
      {created && assignees.problem !== null && (
        <p className="error" role="alert">
          {assignees.problem}
        </p>
      )}
      {!created && tickets.creating && <Thinking>Creating the issues on GitHub…</Thinking>}
      {!created && failure !== null && <p className="error">{failure}</p>}
      <CreatedIssues tickets={tickets} assignees={created ? assignees : null} canPlan={canPlan} />
      {!created && canCreate && (
        <button className="button primary large" disabled={tickets.creating} onClick={onCreate}>
          Create the missing issues
        </button>
      )}
    </>
  );
}

export function PlanningTickets({ view, canPlan, actions, choices, assignees }: Props) {
  const tickets = view.tickets ?? null;
  const writable = canPlan && (view.status === "spec_published" || view.status === "tickets_draft");
  if (tickets === null && view.status !== "spec_published") return null;
  return (
    <div className="planning-tickets">
      <h3>{view.status === "tickets_draft" ? "Who takes what?" : "Stories"}</h3>
      {tickets === null && writable && (
        <button className="button primary large" onClick={actions.propose}>
          Turn the spec into stories
        </button>
      )}
      {tickets === null && !writable && <p className="muted">No stories proposed yet.</p>}
      {tickets?.status === "running" && (
        <Thinking>NikolAI is proposing the stories and tasks…</Thinking>
      )}
      {(tickets?.status === "failed" || tickets?.status === "interrupted") && (
        <TicketsFailure tickets={tickets} canPlan={writable} onRetry={actions.propose} />
      )}
      {tickets?.status === "completed" && started(view, tickets) && (
        <TicketsCreation
          tickets={tickets}
          created={view.status === "tickets_created"}
          canCreate={writable}
          canPlan={canPlan}
          assignees={assignees}
          onCreate={() => {
            actions.create(tickets.revision);
          }}
        />
      )}
      {tickets?.status === "completed" && !started(view, tickets) && (
        // A new revision (a teammate's edit) starts the list afresh, so nobody saves over it.
        <TicketsDraft
          key={String(tickets.revision)}
          tickets={tickets}
          canPlan={writable}
          actions={actions}
          choices={choices}
          assignees={assignees}
        />
      )}
    </div>
  );
}
