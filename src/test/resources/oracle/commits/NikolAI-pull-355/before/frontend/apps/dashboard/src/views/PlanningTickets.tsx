// AI contribution: 50%
/**
 * The proposed tickets of a planning session (#249): the button that asks NikolAI for them once
 * the spec is published, NikolAI proposing them, the reason it couldn't with a retry, and the
 * ranked review list the student renames, merges, splits and drops before saving. "Create
 * issues" then creates the saved list on GitHub (#250): each story and task links to its issue,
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
import { CapacityWarning, CreatedSuggestion } from "./TicketAssignees";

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
        NikolAI couldn't propose the tickets{reason === null ? "." : `: ${reason}`}
      </p>
      {canPlan && (
        <button className="button" onClick={onRetry}>
          Try proposing the tickets again
        </button>
      )}
    </>
  );
}

/** The draft's capacity warning, why suggestions couldn't load, and that unsaved edits aren't in
 *  them yet (#251). */
function DraftAssigneeNotes({
  assignees,
  changed,
}: {
  assignees: AssigneesState;
  changed: boolean;
}) {
  return (
    <>
      <CapacityWarning data={assignees.data} />
      {assignees.problem !== null && <p className="error">{assignees.problem}</p>}
      {changed && assignees.data !== null && (
        <p className="muted">Save the tickets to update the suggestions and the warning.</p>
      )}
    </>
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
      <DraftAssigneeNotes assignees={assignees} changed={changed} />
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
        <>
          <button
            className="button"
            disabled={!changed}
            onClick={() => {
              actions.save(stories, tickets.revision);
            }}
          >
            Save tickets
          </button>
          <button
            className="button"
            disabled={changed}
            onClick={() => {
              actions.create(tickets.revision);
            }}
          >
            Create issues
          </button>
          <p className="muted">
            Nothing is created on GitHub until you click Create issues. Save your changes first.
          </p>
        </>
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
          {story.name}: <IssueLink issue={issues.get(story.key)} />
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
                {task.title}: <IssueLink issue={issues.get(task.key)} />
              </li>
            ))}
          </ul>
        </li>
      ))}
    </ol>
  );
}

/** The issues once "Create issues" was clicked: all created, or some missing with a retry. */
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
          Every story and task is on GitHub. NikolAI won't edit them again, except to give a story,
          and its open tasks that the replaced student had or nobody has, to a suggested teammate
          when you click to.
        </p>
      )}
      {created && <CapacityWarning data={assignees.data} />}
      {created && assignees.problem !== null && (
        <p className="error" role="alert">
          {assignees.problem}
        </p>
      )}
      {!created && tickets.creating && <p>Creating the issues on GitHub…</p>}
      {!created && failure !== null && <p className="error">{failure}</p>}
      <CreatedIssues tickets={tickets} assignees={created ? assignees : null} canPlan={canPlan} />
      {!created && canCreate && (
        <button className="button" disabled={tickets.creating} onClick={onCreate}>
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
      <h4>Tickets</h4>
      {tickets === null && writable && (
        <button className="button" onClick={actions.propose}>
          Propose tickets
        </button>
      )}
      {tickets === null && !writable && <p className="muted">No tickets proposed yet.</p>}
      {tickets?.status === "running" && <p>NikolAI is proposing the stories and tasks…</p>}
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
