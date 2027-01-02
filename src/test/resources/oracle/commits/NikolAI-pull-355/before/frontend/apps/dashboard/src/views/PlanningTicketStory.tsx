// AI contribution: 50%
/**
 * One proposed story in the ticket review (#249): its rank, name, text, acceptance criteria
 * (read-only), effort and challenge, the stories that block it, the milestone and feature label
 * the student picks from the repository's own, the assignee they pick from the team's students
 * (#250), and its tasks with ideal hours. Staff see the same fields with no controls.
 */

import type { StoryAssignees, TicketChoices, TicketStory } from "@nikolai/api-client";
import {
  dropStory,
  dropTask,
  mergeIntoPrevious,
  mergeProblem,
  mergeTaskIntoPrevious,
  splitStory,
  updateStory,
  updateTask,
} from "../lib/planningTickets";
import { IDEAL_HOURS_MAX, IDEAL_HOURS_MIN, STORY_NAME_MAX } from "../lib/inputLimits";
import { DraftSuggestion } from "./TicketAssignees";

type Props = {
  stories: TicketStory[];
  index: number;
  canPlan: boolean;
  choices: TicketChoices | null;
  onChange: (stories: TicketStory[]) => void;
};

/** Whether the pickers are loaded, so a suggestion can be put in one. */
function choices(props: Props): boolean {
  return props.choices !== null;
}

function blockerNames(stories: TicketStory[], story: TicketStory): string {
  const names = (story.blocked_by ?? []).map(
    (key) => stories.find((other) => other.key === key)?.name ?? key,
  );
  return names.length === 0 ? "nothing" : names.join(", ");
}

function MilestoneSelect({ stories, index, canPlan, choices, onChange }: Props) {
  const story = stories[index];
  if (story === undefined) return null;
  const milestones = choices?.milestones ?? [];
  const current = story.milestone_number ?? null;
  const known = milestones.some((milestone) => milestone.number === current);
  return (
    <label>
      Milestone of {story.name}
      <select
        value={current === null ? "" : String(current)}
        disabled={!canPlan || choices === null}
        onChange={(event) => {
          const value = event.target.value;
          onChange(updateStory(stories, index, { milestone_number: value ? Number(value) : null }));
        }}
      >
        <option value="">No milestone</option>
        {current !== null && !known && (
          <option value={String(current)}>Milestone #{current} (not open)</option>
        )}
        {milestones.map((milestone) => (
          <option key={milestone.number} value={String(milestone.number)}>
            {milestone.title}
          </option>
        ))}
      </select>
    </label>
  );
}

function LabelSelect({ stories, index, canPlan, choices, onChange }: Props) {
  const story = stories[index];
  if (story === undefined) return null;
  return (
    <label>
      Feature label of {story.name}
      <select
        value={story.label ?? ""}
        disabled={!canPlan || choices === null}
        onChange={(event) => {
          onChange(updateStory(stories, index, { label: event.target.value || null }));
        }}
      >
        <option value="">No label</option>
        {(choices?.labels ?? []).map((label) => (
          <option key={label} value={label}>
            {label}
          </option>
        ))}
      </select>
    </label>
  );
}

function AssigneeSelect({ stories, index, canPlan, choices, onChange }: Props) {
  const story = stories[index];
  if (story === undefined) return null;
  const students = choices?.assignees ?? [];
  // Keep a saved assignee visible before the choices load, or after they left the team.
  const current = story.assignee ?? null;
  const logins = current === null || students.includes(current) ? students : [current, ...students];
  return (
    <label>
      Assignee of {story.name}
      <select
        value={story.assignee ?? ""}
        disabled={!canPlan || choices === null}
        onChange={(event) => {
          onChange(updateStory(stories, index, { assignee: event.target.value || null }));
        }}
      >
        <option value="">No assignee</option>
        {logins.map((login) => (
          <option key={login} value={login}>
            {login}
          </option>
        ))}
      </select>
    </label>
  );
}

type TaskProps = Omit<Props, "choices"> & { story: TicketStory; taskIndex: number };

/** Split the story before this task, merge it with the one above, or drop it; staff never see these. */
function TaskButtons({
  stories,
  index,
  onChange,
  story,
  taskIndex,
  which,
}: TaskProps & { which: string }) {
  return (
    <>
      {taskIndex > 0 && (
        <button
          className="button small"
          onClick={() => {
            onChange(splitStory(stories, index, taskIndex, crypto.randomUUID()));
          }}
        >
          Split here
        </button>
      )}
      {taskIndex > 0 && (
        <button
          className="button small"
          aria-label={`Merge ${which} with the task above`}
          onClick={() => {
            onChange(mergeTaskIntoPrevious(stories, index, taskIndex));
          }}
        >
          Merge with the task above
        </button>
      )}
      {story.tasks.length > 1 && (
        <button
          className="button small"
          aria-label={`Drop ${which}`}
          onClick={() => {
            onChange(dropTask(stories, index, taskIndex));
          }}
        >
          Drop task
        </button>
      )}
    </>
  );
}

function TaskRow(props: TaskProps) {
  const { stories, index, canPlan, onChange, story, taskIndex } = props;
  const task = story.tasks[taskIndex];
  if (task === undefined) return null;
  const which = `task ${String(taskIndex + 1)} of ${story.name}`;
  return (
    <li>
      <input
        aria-label={`Task ${String(taskIndex + 1)} of ${story.name}`}
        value={task.title}
        readOnly={!canPlan}
        onChange={(event) => {
          onChange(updateTask(stories, index, taskIndex, { title: event.target.value }));
        }}
      />
      <input
        aria-label={`Ideal hours of ${which}`}
        type="number"
        min={IDEAL_HOURS_MIN}
        max={IDEAL_HOURS_MAX}
        step={0.5}
        value={task.ideal_hours}
        readOnly={!canPlan}
        onChange={(event) => {
          const hours = Number(event.target.value);
          onChange(updateTask(stories, index, taskIndex, { ideal_hours: hours }));
        }}
      />
      h{canPlan && <TaskButtons {...props} which={which} />}
    </li>
  );
}

function Tasks({ stories, index, canPlan, onChange }: Omit<Props, "choices">) {
  const story = stories[index];
  if (story === undefined) return null;
  return (
    <ul className="ticket-tasks">
      {story.tasks.map((task, taskIndex) => (
        <TaskRow
          key={task.key}
          stories={stories}
          index={index}
          canPlan={canPlan}
          onChange={onChange}
          story={story}
          taskIndex={taskIndex}
        />
      ))}
    </ul>
  );
}

function StoryActions({ stories, index, onChange }: Omit<Props, "choices" | "canPlan">) {
  const problem = mergeProblem(stories, index);
  return (
    <div className="confirm-actions">
      {index > 0 && (
        <button
          className="button small"
          disabled={problem !== null}
          onClick={() => {
            onChange(mergeIntoPrevious(stories, index));
          }}
        >
          Merge into the story above
        </button>
      )}
      {stories.length > 1 && (
        <button
          className="button small"
          onClick={() => {
            onChange(dropStory(stories, index));
          }}
        >
          Drop story
        </button>
      )}
      {index > 0 && problem !== null && <p className="muted">{problem}</p>}
    </div>
  );
}

function Criteria({ story }: { story: TicketStory }) {
  return (
    <ul className="ticket-criteria" aria-label={`Acceptance criteria of ${story.name}`}>
      {story.acceptance_criteria.map((criterion) => (
        <li key={criterion}>{criterion}</li>
      ))}
    </ul>
  );
}

export function PlanningTicketStory(props: Props & { suggestion?: StoryAssignees | undefined }) {
  const { stories, index, canPlan, onChange, suggestion } = props;
  const story = stories[index];
  if (story === undefined) return null;
  const hours = story.tasks.reduce((total, task) => total + task.ideal_hours, 0);
  return (
    <li className="ticket-story">
      <label>
        Name of story {index + 1}
        <input
          value={story.name}
          maxLength={STORY_NAME_MAX}
          readOnly={!canPlan}
          onChange={(event) => {
            onChange(updateStory(stories, index, { name: event.target.value }));
          }}
        />
      </label>
      <p>{story.story}</p>
      <Criteria story={story} />
      <p className="muted">
        Effort {story.effort}/5 · challenge {story.challenge}/5 · {hours} h · blocked by{" "}
        {blockerNames(stories, story)}
      </p>
      <div className="ticket-choices">
        <MilestoneSelect {...props} />
        <LabelSelect {...props} />
        <AssigneeSelect {...props} />
      </div>
      <DraftSuggestion
        name={story.name}
        entry={suggestion}
        current={story.assignee ?? null}
        canPlan={canPlan && choices(props)}
        onUse={(login) => {
          onChange(updateStory(stories, index, { assignee: login }));
        }}
      />
      <Tasks stories={stories} index={index} canPlan={canPlan} onChange={onChange} />
      {canPlan && <StoryActions stories={stories} index={index} onChange={onChange} />}
    </li>
  );
}
