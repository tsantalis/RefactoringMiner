// AI contribution: 50%
/** The words the User stories card shows for a story's estimates and its "Fill in" (#252). */

import type {
  BoardEstimates,
  EmptyFields,
  EstimateValues,
  FillInView,
  StoryEstimates,
} from "@nikolai/api-client";
import { IDEAL_HOURS_MAX, IDEAL_HOURS_MIN, STORY_POINTS_MAX } from "./inputLimits";

/** Story points, priority or risk, named as the backend names them. */
export type EstimateField = BoardEstimates["boards"][number]["written"][number];

/** Each single-value estimate's name, as the course's user story template writes it, in its
 *  order. */
export const FIELD_LABELS: Record<EstimateField, string> = {
  story_points: "Story points",
  priority: "Priority",
  risk: "Risk",
};
export const ESTIMATE_FIELDS = Object.keys(FIELD_LABELS) as EstimateField[];

/** Priority and risk, as the course's user story template offers them. */
export const LEVELS = ["High", "Medium", "Low"] as const;
export type Level = (typeof LEVELS)[number];

/** What the student edits in the table: the single values, and one hours box per suggested
 *  task, by its position, so two tasks with the same name keep their own time. Null is a value
 *  left out. */
export interface FillInDraft {
  story_points: number | null;
  priority: Level | null;
  risk: Level | null;
  hours: (number | null)[];
}

/** The table as it opens: the suggestion's values. */
export function draftFrom(suggestion: EstimateValues): FillInDraft {
  return {
    story_points: suggestion.story_points ?? null,
    priority: suggestion.priority ?? null,
    risk: suggestion.risk ?? null,
    hours: (suggestion.tasks ?? []).map((task) => task.ideal_hours),
  };
}

/** One line with a story's estimates as its issue text holds them now. */
export function estimatesLine(estimates: StoryEstimates): string {
  const untimed = estimates.tasks.filter((task) => task.ideal_time === null).length;
  const fields = ESTIMATE_FIELDS.map(
    (field) => `${FIELD_LABELS[field]}: ${estimates[field] ?? "not set"}`,
  );
  if (estimates.tasks.length > 0) {
    fields.push(
      `${String(untimed)} of ${String(estimates.tasks.length)} tasks without an ideal time`,
    );
  }
  return fields.join(" · ");
}

/** The values as a short list, such as `story points 5, risk Medium, "Add the page" 2h`. */
export function valuesSummary(values: EstimateValues): string {
  const parts: string[] = [];
  for (const field of ESTIMATE_FIELDS) {
    const value = values[field];
    if (value != null) parts.push(`${FIELD_LABELS[field].toLowerCase()} ${String(value)}`);
  }
  for (const task of values.tasks ?? []) {
    parts.push(`"${task.text}" ${String(task.ideal_hours)}h`);
  }
  return parts.join(", ");
}

/** Whether there are no values at all to write or report. */
export function isEmpty(values: EstimateValues): boolean {
  return valuesSummary(values) === "";
}

/** Why the edited values can't be written yet, or null when they can. */
export function draftProblem(draft: FillInDraft): string | null {
  const hours = draft.hours.filter((value) => value !== null);
  if (draft.story_points === null && !draft.priority && !draft.risk && hours.length === 0) {
    return "Choose at least one value to write.";
  }
  const points = draft.story_points;
  if (points != null && (!Number.isInteger(points) || points < 1 || points > STORY_POINTS_MAX)) {
    return `Story points are a whole number from 1 to ${String(STORY_POINTS_MAX)}.`;
  }
  if (hours.some((value) => !(value >= IDEAL_HOURS_MIN && value <= IDEAL_HOURS_MAX))) {
    return `Ideal times are from ${String(IDEAL_HOURS_MIN)} to ${String(IDEAL_HOURS_MAX)} hours.`;
  }
  return null;
}

/** The confirm request: every field named, a cleared one as null so it isn't written, and
 *  each task kept in the suggestion's order with the hours of its own box. */
export function confirmBody(draft: FillInDraft, suggestion: EstimateValues): EstimateValues {
  return {
    story_points: draft.story_points,
    priority: draft.priority,
    risk: draft.risk,
    tasks: (suggestion.tasks ?? []).flatMap((task, index) => {
      const hours = draft.hours[index];
      return hours == null ? [] : [{ text: task.text, ideal_hours: hours }];
    }),
  };
}

/** Whether the story left any estimate empty, so there is something to fill in. */
export function hasEmptyFields(empty: EmptyFields): boolean {
  return empty.story_points || empty.priority || empty.risk || empty.tasks.length > 0;
}

/** Whether a suggestion is on its way or being written: no new one can be asked for then. */
export function isPending(fillIn: FillInView | null): boolean {
  return fillIn !== null && ["running", "writing"].includes(fillIn.status);
}

/** The draft with the hours box of task `index` set, or left out when it is cleared. */
export function withTaskHours(draft: FillInDraft, index: number, value: string): FillInDraft {
  const set = value === "" ? null : Number(value);
  return { ...draft, hours: draft.hours.map((each, at) => (at === index ? set : each)) };
}

/** Why a story has nothing for "Fill in" to suggest: every estimate is filled in, or the server
 *  found the only tasks without a time too long to suggest one for (`tasks_too_long`). */
export function nothingToFill(empty: EmptyFields): string {
  return empty.tasks_too_long
    ? "A task without an ideal time is too long for NikolAI to suggest one. Add its time on GitHub."
    : "Every estimate is filled in.";
}
