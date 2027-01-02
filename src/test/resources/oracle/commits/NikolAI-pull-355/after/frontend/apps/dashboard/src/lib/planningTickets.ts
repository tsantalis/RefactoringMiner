// AI contribution: 50%
/**
 * The ticket step of a planning session (#249): ask NikolAI to propose the stories and tasks of
 * the published spec, edit them, save the whole edited list with the revision the student
 * saw, and create that list as issues on GitHub (#250). Merging, splitting and dropping are
 * done here, keeping every blocking link pointing at a story that is still in the list; the
 * server checks the result again before saving it.
 */

import { useEffect, useState } from "react";
import type { TicketChoices, TicketStory, TicketTask } from "@nikolai/api-client";
import type { Accept, Active } from "./planningSession";
import type { AssigneesState } from "./ticketAssignees";
import type { DashboardClient, TicketsAction } from "./api";
import {
  IDEAL_HOURS_MAX,
  STORY_CRITERIA_MAX,
  STORY_NAME_MAX,
  STORY_TASKS_MAX,
  TASK_TITLE_MAX,
} from "./inputLimits";

export type TicketActions = {
  propose: () => void;
  save: (stories: TicketStory[], revision: number) => void;
  create: (revision: number) => void;
};

/** What the ticket review needs: its writes, the repository's milestones and labels, and the
 *  suggested assignees (#251). */
export type TicketsProps = {
  actions: TicketActions;
  choices: TicketChoices | null;
  assignees: AssigneesState;
};

function blockers(story: TicketStory): string[] {
  return story.blocked_by ?? [];
}

/** Point every link at `from` to `to` instead (or drop it when `to` is null), once each. */
function relink(stories: TicketStory[], from: string, to: string | null): TicketStory[] {
  return stories.map((story) => {
    const linked = blockers(story).map((key) => (key === from ? to : key));
    const kept = linked.filter((key): key is string => key !== null && key !== story.key);
    return { ...story, blocked_by: [...new Set(kept)] };
  });
}

/** The keys of every story that `key` blocks, directly or through other stories. */
function blockedByKey(stories: TicketStory[], key: string): Set<string> {
  const found = new Set<string>();
  const waiting = [key];
  for (let current = waiting.pop(); current !== undefined; current = waiting.pop()) {
    for (const story of stories) {
      if (!found.has(story.key) && blockers(story).includes(current)) {
        found.add(story.key);
        waiting.push(story.key);
      }
    }
  }
  return found;
}

/** A story's ideal hours: its tasks' added up. */
export function storyHours(story: TicketStory): number {
  return story.tasks.reduce((total, task) => total + task.ideal_hours, 0);
}

/** Change one story, leaving the others as they are. */
export function updateStory(
  stories: TicketStory[],
  index: number,
  change: Partial<TicketStory>,
): TicketStory[] {
  return stories.map((story, at) => (at === index ? { ...story, ...change } : story));
}

/** Change one task of one story. */
export function updateTask(
  stories: TicketStory[],
  index: number,
  taskIndex: number,
  change: Partial<TicketTask>,
): TicketStory[] {
  const story = stories[index];
  if (story === undefined) return stories;
  const tasks = story.tasks.map((task, at) => (at === taskIndex ? { ...task, ...change } : task));
  return updateStory(stories, index, { tasks });
}

/** Drop a story; stories it blocked are no longer blocked by it. */
export function dropStory(stories: TicketStory[], index: number): TicketStory[] {
  const dropped = stories[index];
  if (dropped === undefined || stories.length < 2) return stories;
  return relink(
    stories.filter((_, at) => at !== index),
    dropped.key,
    null,
  );
}

/** Drop one task; a story keeps at least one. */
export function dropTask(stories: TicketStory[], index: number, taskIndex: number): TicketStory[] {
  const story = stories[index];
  if (story === undefined || story.tasks.length < 2) return stories;
  return updateStory(stories, index, { tasks: story.tasks.filter((_, at) => at !== taskIndex) });
}

/** The list with the item at `index` merged into the one above it, which becomes `combined`. */
function mergedAt<T>(items: T[], index: number, combined: T): T[] {
  return items.flatMap((item, at) => {
    if (at === index) return [];
    return at === index - 1 ? [combined] : [item];
  });
}

/** Merge a task into the one above it: titles joined, hours added up, both within a task's limits. */
export function mergeTaskIntoPrevious(
  stories: TicketStory[],
  index: number,
  taskIndex: number,
): TicketStory[] {
  const story = stories[index];
  const above = story?.tasks[taskIndex - 1];
  const merged = story?.tasks[taskIndex];
  if (story === undefined || above === undefined || merged === undefined) return stories;
  const combined: TicketTask = {
    ...above,
    title: `${above.title}; ${merged.title}`.slice(0, TASK_TITLE_MAX),
    ideal_hours: Math.min(above.ideal_hours + merged.ideal_hours, IDEAL_HOURS_MAX),
  };
  return updateStory(stories, index, { tasks: mergedAt(story.tasks, taskIndex, combined) });
}

function mergedCriteria(above: TicketStory, merged: TicketStory): string[] {
  return [...new Set([...above.acceptance_criteria, ...merged.acceptance_criteria])];
}

/** Why the story can't merge into the one above, or null when the result is a valid story. */
export function mergeProblem(stories: TicketStory[], index: number): string | null {
  const above = stories[index - 1];
  const merged = stories[index];
  if (above === undefined || merged === undefined) return null;
  const tasks = above.tasks.length + merged.tasks.length;
  if (tasks > STORY_TASKS_MAX) {
    return `Together these stories have ${String(tasks)} tasks; a story can have ${String(STORY_TASKS_MAX)}.`;
  }
  const criteria = mergedCriteria(above, merged).length;
  if (criteria > STORY_CRITERIA_MAX) {
    return `Together these stories have ${String(criteria)} acceptance criteria; a story can have ${String(STORY_CRITERIA_MAX)}.`;
  }
  return null;
}

/**
 * Merge a story into the one above it: the one above keeps its name and text, gains the other's
 * criteria, tasks and blockers, and takes the higher effort and challenge. Links to the merged
 * story now point at the one above, and a blocker that now waits on the merged story is dropped,
 * so the links never form a cycle.
 */
export function mergeIntoPrevious(stories: TicketStory[], index: number): TicketStory[] {
  const above = stories[index - 1];
  const merged = stories[index];
  if (above === undefined || merged === undefined) return stories;
  const combined: TicketStory = {
    ...above,
    acceptance_criteria: mergedCriteria(above, merged),
    effort: Math.max(above.effort, merged.effort),
    challenge: Math.max(above.challenge, merged.challenge),
    blocked_by: [...blockers(above), ...blockers(merged)],
    tasks: [...above.tasks, ...merged.tasks],
  };
  const relinked = relink(mergedAt(stories, index, combined), merged.key, above.key);
  const waiting = blockedByKey(relinked, above.key);
  return relinked.map((story) =>
    story.key === above.key
      ? { ...story, blocked_by: blockers(story).filter((key) => !waiting.has(key)) }
      : story,
  );
}

/** Split a story before `taskIndex`: those tasks become a new story, right below it. */
export function splitStory(
  stories: TicketStory[],
  index: number,
  taskIndex: number,
  newKey: string,
): TicketStory[] {
  const story = stories[index];
  if (story === undefined || taskIndex < 1 || taskIndex >= story.tasks.length) return stories;
  const first = { ...story, tasks: story.tasks.slice(0, taskIndex) };
  const second: TicketStory = {
    ...story,
    key: newKey,
    name: `${story.name} (part 2)`.slice(0, STORY_NAME_MAX),
    tasks: story.tasks.slice(taskIndex),
  };
  return [...stories.slice(0, index), first, second, ...stories.slice(index + 1)];
}

/** The proposal's writes for the open planning session; each result goes through `accept`. */
export function planningTicketsActions({
  client,
  active,
  accept,
}: {
  client: DashboardClient;
  active: Active | null;
  accept: Accept;
}): TicketActions {
  /**
   * Send a write. A refused stale edit first shows the teammate's version, then why; a failed
   * "Create issues" first shows what GitHub did create, so the student sees what is missing.
   */
  function send(action: TicketsAction): void {
    if (active === null) return;
    const { owner, repo, view } = active;
    const id = view.planning_session_id;
    void client
      .planningWrite([owner, repo, id], { resource: "tickets", action })
      .then(async (result) => {
        const stale = result.kind === "conflict" && result.code === "tickets_changed";
        if (
          stale ||
          (action.kind === "create" && result.kind !== "ok" && result.kind !== "signed-out")
        ) {
          const fresh = await client.getPlanningSession(owner, repo, id);
          if (fresh.kind === "ok") accept(owner, repo, fresh);
        }
        accept(owner, repo, result);
      });
  }
  return {
    propose: () => {
      send({ kind: "propose" });
    },
    save: (stories, revision) => {
      send({ kind: "edit", body: { stories, revision } });
    },
    create: (revision) => {
      send({ kind: "create", body: { revision } });
    },
  };
}

/** The repository's milestones and labels, read once a proposal is there to review. */
export function useTicketChoices(
  client: DashboardClient,
  active: Active | null,
): TicketChoices | null {
  const [choices, setChoices] = useState<{ id: string; data: TicketChoices } | null>(null);
  const id = active?.view.planning_session_id ?? null;
  const ready = active?.view.tickets?.status === "completed";
  const owner = active?.owner ?? "";
  const repo = active?.repo ?? "";
  useEffect(() => {
    if (!ready || id === null) return;
    const controller = new AbortController();
    void client.getTicketChoices(owner, repo, id, controller.signal).then((result) => {
      if (result.kind === "ok") setChoices({ id, data: result.data });
    });
    return () => {
      controller.abort();
    };
  }, [client, owner, repo, id, ready]);
  return choices !== null && choices.id === id ? choices.data : null;
}
