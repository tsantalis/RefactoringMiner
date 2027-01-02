// AI contribution: 50%
/**
 * Proposing and reviewing a planning session's tickets (#249) and creating them on GitHub (#250),
 * with only `fetch` mocked.
 */

import { fireEvent, render, screen, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
const PLANNING_SESSION_PATH = `repos/${REPO}/planning/sessions/${ID}`;
const TICKETS_PATH = `${PLANNING_SESSION_PATH}/tickets`;
const CHOICES_PATH = `${TICKETS_PATH}/choices`;
const CREATE_PATH = `${TICKETS_PATH}/create`;
const DRIVER = { id: "44444444-4444-4444-8444-444444444444", login: "alice" };
const MILESTONE = { number: 3, title: "Iteration 3", due_on: null };
const ROUND = {
  number: 1,
  status: "completed",
  failure_code: null,
  failure_reason: null,
  questions: [],
  answers: [],
};
const SPEC = {
  status: "completed",
  title: "Team ideas page",
  body: "## Problem Statement",
  revision: 0,
  issue_number: 90,
  issue_url: `https://github.com/${REPO}/issues/90`,
  published: true,
};
const CHOICES = {
  milestones: [MILESTONE, { number: 4, title: "Iteration 4", due_on: null }],
  labels: ["planning", "dashboard"],
  assignees: ["alice", "carol"],
};

type Route = (init: RequestInit | undefined) => Response;

function story(key: string, name: string, blockedBy: string[], tasks: string[]) {
  return {
    key,
    name,
    story: `As a student, I want ${name}, so that we plan.`,
    acceptance_criteria: [`${name} works`],
    effort: 3,
    challenge: 2,
    blocked_by: blockedBy,
    tasks: tasks.map((title, at) => ({ key: `${key}-t${String(at)}`, title, ideal_hours: 2 })),
    milestone_number: 3,
    label: null,
    assignee: null,
  };
}

const STORIES = [
  story("S1", "Ideas page", [], ["List the ideas", "Show authors"]),
  story("S2", "Export", ["S1"], ["Add the button"]),
];

function tickets(change: object = {}) {
  return {
    status: "completed",
    failure_code: null,
    failure_reason: null,
    stories: STORIES,
    revision: 0,
    creating: false,
    creation_failure: null,
    issues: [],
    ...change,
  };
}

function planningSession(status: string, ticketsView: object | null) {
  return {
    planning_session_id: ID,
    status,
    driver: DRIVER,
    milestone: MILESTONE,
    issues: [],
    round: ROUND,
    rounds: [ROUND],
    spec: SPEC,
    tickets: ticketsView,
  };
}

function options(status: string) {
  const summary = { planning_session_id: ID, repository: REPO, status, driver: DRIVER };
  return {
    has_project_requirements: true,
    planning_sessions: [{ ...summary, milestone: MILESTONE, updated_at: "2026-11-29T12:00:00Z" }],
    repositories: [],
  };
}

function open(status: string, routes: Record<string, Route>, canPlan = true): Call[] {
  const calls: Call[] = [];
  const planned: Record<string, Route> = {
    [`teams/${TEAM.id}/planning`]: () => json(200, { ...PLANNING, can_plan: canPlan }),
    [`teams/${TEAM.id}/planning/brainstorm`]: () =>
      json(200, { label: "brainstorm", repositories: [] }),
    [`teams/${TEAM.id}/planning/sessions/options`]: () => json(200, options(status)),
    [CHOICES_PATH]: () => json(200, CHOICES),
    ...routes,
  };
  const fetchImpl: FetchLike = (url, init) => {
    calls.push({ url, init });
    const path = url.slice("https://api.test/api/".length);
    const route = planned[path] ?? (() => json(404, { detail: "Not Found" }));
    return Promise.resolve(route(init));
  };
  render(
    <PlanningPage
      client={new DashboardClient("https://api.test", fetchImpl)}
      teamId={TEAM.id}
      viewerId={DRIVER.id}
      back={null}
      onSignedOut={() => {}}
    />,
  );
  return calls;
}

async function openSession(): Promise<HTMLElement> {
  const card = await screen.findByRole("region", { name: "Planning sessions" });
  fireEvent.click(
    await within(card).findByRole("button", { name: `Open planning session ${ID.slice(0, 8)}` }),
  );
  return card;
}

function sent(calls: Call[], path: string, method: string): Call[] {
  return calls.filter(
    (call) => call.url === `https://api.test/api/${path}` && call.init?.method === method,
  );
}

type SavedStory = {
  key: string;
  name: string;
  tasks: object[];
  label: string | null;
  milestone_number: number | null;
  assignee: string | null;
};

function savedEdit(calls: Call[]): { revision: number; stories: SavedStory[] } {
  const body = sent(calls, TICKETS_PATH, "PUT")[0]?.init?.body;
  if (typeof body !== "string") throw new Error("No edit was sent");
  return JSON.parse(body) as { revision: number; stories: SavedStory[] };
}

function savedStories(calls: Call[]): SavedStory[] {
  return savedEdit(calls).stories;
}

async function draftOpen(stories = STORIES): Promise<{ card: HTMLElement; calls: Call[] }> {
  const calls = open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () =>
      json(200, planningSession("tickets_draft", tickets({ stories }))),
    [TICKETS_PATH]: () => json(200, planningSession("tickets_draft", tickets({ revision: 1 }))),
  });
  const card = await openSession();
  await within(card).findByRole("textbox", { name: "Name of story 1" });
  return { card, calls };
}

it("proposes the tickets of a published spec, then lists them ranked with links and hours", async () => {
  const calls = open("spec_published", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("spec_published", null)),
    [TICKETS_PATH]: () => json(200, planningSession("tickets_draft", tickets())),
  });
  const card = await openSession();

  fireEvent.click(await within(card).findByRole("button", { name: "Turn the spec into stories" }));

  const first = await within(card).findByRole("textbox", { name: "Name of story 1" });
  expect((first as HTMLInputElement).value).toBe("Ideas page");
  expect(within(card).getByText(/4 h · blocked by nothing/)).toBeDefined();
  expect(within(card).getByText(/2 h · blocked by Ideas page/)).toBeDefined();
  const criteria = within(card).getByRole("list", { name: "Acceptance criteria of Export" });
  expect(within(criteria).getByText("Export works")).toBeDefined();
  expect(sent(calls, TICKETS_PATH, "POST")).toHaveLength(1);
  expect(within(card).getByText(/Nothing is on GitHub until you create it/)).toBeDefined();
});

it("renames a story and saves the list with the revision it was made from", async () => {
  const { card, calls } = await draftOpen();

  const name = within(card).getByRole("textbox", { name: "Name of story 1" });
  fireEvent.change(name, { target: { value: "Ideas board" } });
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  await within(card).findByRole("textbox", { name: "Name of story 1" });
  expect(savedEdit(calls).revision).toBe(0);
  expect(savedStories(calls).map((item) => item.name)).toEqual(["Ideas board", "Export"]);
});

it("drops, merges and splits stories before saving", async () => {
  const { card, calls } = await draftOpen();

  fireEvent.click(within(card).getByRole("button", { name: "Merge into the story above" }));
  expect(within(card).queryByRole("textbox", { name: "Name of story 2" })).toBeNull();
  fireEvent.click(within(card).getAllByRole("button", { name: "Split here" })[1] as HTMLElement);
  fireEvent.click(within(card).getAllByRole("button", { name: "Drop story" })[0] as HTMLElement);
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  const saved = savedStories(calls);
  expect(saved).toHaveLength(1);
  expect(saved[0]?.name).toBe("Ideas page (part 2)");
  expect(saved[0]?.tasks).toHaveLength(1);
});

it("merges a task with the one above before saving", async () => {
  const { card, calls } = await draftOpen();

  fireEvent.click(
    within(card).getByRole("button", { name: "Merge task 2 of Ideas page with the task above" }),
  );
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  expect(savedStories(calls)[0]?.tasks).toEqual([
    { key: "S1-t0", title: "List the ideas; Show authors", ideal_hours: 4 },
  ]);
});

it("turns Merge off, saying why, when the merged story would have too many tasks", async () => {
  const many = (prefix: string) => Array.from({ length: 8 }, (_, at) => `${prefix} ${String(at)}`);
  const { card } = await draftOpen([
    story("S1", "Ideas page", [], many("Ideas task")),
    story("S2", "Export", [], many("Export task")),
  ]);

  const merge = within(card).getByRole("button", { name: "Merge into the story above" });

  expect((merge as HTMLButtonElement).disabled).toBe(true);
  expect(
    within(card).getByText("Together these stories have 16 tasks; a story can have 15."),
  ).toBeDefined();
});

it("offers only the repository's milestones and labels, and saves the student's pick", async () => {
  const { card, calls } = await draftOpen();

  const label = await within(card).findByRole("combobox", { name: "Feature label of Export" });
  await within(label).findByRole("option", { name: "dashboard" });
  const labels = within(label)
    .getAllByRole("option")
    .map((option) => option.textContent);
  expect(labels).toEqual(["No label", "planning", "dashboard"]);
  fireEvent.change(label, { target: { value: "dashboard" } });
  const milestone = within(card).getByRole("combobox", { name: "Milestone of Export" });
  fireEvent.change(milestone, { target: { value: "4" } });
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  const saved = savedStories(calls);
  expect(saved[1]).toMatchObject({ label: "dashboard", milestone_number: 4 });
});

it("says which story's label GitHub no longer has when the save is refused", async () => {
  const message = 'The label of "Export" isn\'t a feature label. Pick another.';
  const calls = open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("tickets_draft", tickets())),
    [TICKETS_PATH]: () => json(409, { detail: { code: "unknown_label", story: "S2", message } }),
  });
  const card = await openSession();
  const name = await within(card).findByRole("textbox", { name: "Name of story 1" });

  fireEvent.change(name, { target: { value: "Ideas board" } });
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  expect((await within(card).findByRole("alert")).textContent).toBe(message);
  expect(sent(calls, TICKETS_PATH, "PUT")).toHaveLength(1);
});

it("shows why the tickets couldn't be proposed and retries", async () => {
  const failed = tickets({
    status: "failed",
    failure_code: "invalid_reply",
    failure_reason: "The AI model's answer couldn't be used. Try again.",
    stories: [],
  });
  const calls = open("spec_published", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("spec_published", failed)),
    [TICKETS_PATH]: () => json(200, planningSession("tickets_draft", tickets())),
  });
  const card = await openSession();

  const alert = await within(card).findByText(/NikolAI couldn't propose the stories/);
  expect(alert.textContent).toContain("couldn't be used");
  fireEvent.click(within(card).getByRole("button", { name: "Try again" }));

  expect(await within(card).findByRole("textbox", { name: "Name of story 1" })).toBeDefined();
  expect(sent(calls, TICKETS_PATH, "POST")).toHaveLength(1);
});

it("lets staff read the tickets with every control off", async () => {
  const calls = open(
    "tickets_draft",
    { [PLANNING_SESSION_PATH]: () => json(200, planningSession("tickets_draft", tickets())) },
    false,
  );
  const card = await openSession();

  const name = await within(card).findByRole("textbox", { name: "Name of story 1" });

  expect(name.hasAttribute("readonly")).toBe(true);
  expect(within(card).queryByRole("button", { name: "Save changes" })).toBeNull();
  expect(within(card).queryByRole("button", { name: "Drop story" })).toBeNull();
  expect(within(card).queryByRole("button", { name: "Split here" })).toBeNull();
  const label = within(card).getByRole("combobox", { name: "Feature label of Export" });
  expect((label as HTMLSelectElement).disabled).toBe(true);
  const assignee = within(card).getByRole("group", { name: "Assignee of Export" });
  const carol = await within(assignee).findByRole("button", { name: "carol" });
  expect((carol as HTMLButtonElement).disabled).toBe(true);
  expect(sent(calls, TICKETS_PATH, "PUT")).toHaveLength(0);
  expect(sent(calls, TICKETS_PATH, "POST")).toHaveLength(0);
  expect(within(card).queryByRole("button", { name: "Create on GitHub" })).toBeNull();
});

const ISSUES = [
  { key: "S1", number: 91, url: `https://github.com/${REPO}/issues/91` },
  { key: "S1-t0", number: 92, url: `https://github.com/${REPO}/issues/92` },
];

it("picks a student of the team as a story's assignee and saves it", async () => {
  const { card, calls } = await draftOpen();

  const assignee = await within(card).findByRole("group", { name: "Assignee of Export" });
  const carol = await within(assignee).findByRole("button", { name: "carol" });
  fireEvent.click(carol);
  expect(carol.getAttribute("aria-pressed")).toBe("true");
  const workload = within(card).getByRole("list", { name: "Team workload" });
  expect(within(workload).getByText("2 h")).toBeDefined();
  fireEvent.click(within(card).getByRole("button", { name: "Save changes" }));

  expect(savedStories(calls).map((item) => item.assignee)).toEqual([null, "carol"]);
});

it("clears a story's assignee when their face is tapped again", async () => {
  const { card } = await draftOpen();
  const assignee = await within(card).findByRole("group", { name: "Assignee of Export" });
  const carol = await within(assignee).findByRole("button", { name: "carol" });

  fireEvent.click(carol);
  fireEvent.click(carol);

  expect(carol.getAttribute("aria-pressed")).toBe("false");
  const save = within(card).getByRole("button", { name: "Save changes" });
  expect((save as HTMLButtonElement).disabled).toBe(true);
});

it("creates the saved list's issues and links each one, with nothing left to edit", async () => {
  const created = tickets({
    issues: ISSUES.concat([
      { key: "S1-t1", number: 93, url: `https://github.com/${REPO}/issues/93` },
      { key: "S2", number: 94, url: `https://github.com/${REPO}/issues/94` },
      { key: "S2-t0", number: 95, url: `https://github.com/${REPO}/issues/95` },
    ]),
  });
  const calls = open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("tickets_draft", tickets())),
    [CREATE_PATH]: () => json(200, planningSession("tickets_created", created)),
  });
  const card = await openSession();
  const name = await within(card).findByRole("textbox", { name: "Name of story 1" });

  fireEvent.change(name, { target: { value: "Ideas board" } });
  const create = within(card).getByRole("button", { name: "Create on GitHub" });
  expect((create as HTMLButtonElement).disabled).toBe(true);
  fireEvent.change(name, { target: { value: "Ideas page" } });
  fireEvent.click(create);

  const link = await within(card).findByRole("link", { name: "#91" });
  expect(link.getAttribute("href")).toBe(`https://github.com/${REPO}/issues/91`);
  expect(within(card).getByRole("link", { name: "#95" })).toBeDefined();
  const body = sent(calls, CREATE_PATH, "POST")[0]?.init?.body;
  expect(typeof body === "string" ? JSON.parse(body) : null).toEqual({
    revision: 0,
  });
  expect(within(card).queryByRole("button", { name: "Create on GitHub" })).toBeNull();
  expect(within(card).queryByRole("button", { name: "Save changes" })).toBeNull();
});

it("shows which issues were created when GitHub fails partway, and creates the rest", async () => {
  let attempts = 0;
  const partial = tickets({
    issues: ISSUES,
    creation_failure:
      "GitHub refused. The issues listed were created; try again to create the rest.",
  });
  const calls = open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () =>
      json(200, planningSession("tickets_draft", attempts === 0 ? tickets() : partial)),
    [CREATE_PATH]: () => {
      attempts += 1;
      return attempts === 1
        ? json(503, { detail: { code: "github_unavailable" } })
        : json(200, planningSession("tickets_created", tickets({ issues: ISSUES })));
    },
  });
  const card = await openSession();
  fireEvent.click(await within(card).findByRole("button", { name: "Create on GitHub" }));

  expect(await within(card).findByRole("link", { name: "#92" })).toBeDefined();
  expect(within(card).getByText(/try again to create the rest/)).toBeDefined();
  const export_ = within(card).getByRole("listitem", { name: "Issues of Export" });
  expect(within(export_).getAllByText("Not created yet")).toHaveLength(2);
  expect(within(card).queryByRole("button", { name: "Save changes" })).toBeNull();
  fireEvent.click(within(card).getByRole("button", { name: "Create the missing issues" }));

  await within(card).findByText(/Every story and task is on GitHub/);
  expect(sent(calls, CREATE_PATH, "POST")).toHaveLength(2);
});

it("keeps the list editable, saying why, when GitHub fails before creating anything", async () => {
  const failure = "GitHub refused. The issues listed were created; try again to create the rest.";
  const failed = tickets({ creation_failure: failure });
  open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("tickets_draft", failed)),
  });
  const card = await openSession();

  expect(await within(card).findByText(failure)).toBeDefined();
  expect(within(card).getByRole("textbox", { name: "Name of story 1" })).toBeDefined();
  expect(within(card).getByRole("button", { name: "Create on GitHub" })).toBeDefined();
});

it("shows the issues being created while another attempt holds the list", async () => {
  open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () =>
      json(200, planningSession("tickets_draft", tickets({ creating: true }))),
  });
  const card = await openSession();

  expect(await within(card).findByText("Creating the issues on GitHub…")).toBeDefined();
  expect(within(card).queryByRole("textbox", { name: "Name of story 1" })).toBeNull();
});

it("offers a list instead of faces when the team is too big for them", async () => {
  const students = ["alice", "bob", "carol", "dan", "erin", "frank", "grace"];
  open("tickets_draft", {
    [PLANNING_SESSION_PATH]: () => json(200, planningSession("tickets_draft", tickets())),
    [CHOICES_PATH]: () => json(200, { ...CHOICES, assignees: students }),
  });
  const card = await openSession();

  const assignee = await within(card).findByRole("combobox", { name: "Assignee of Export" });

  expect(within(assignee).getAllByRole("option")).toHaveLength(students.length + 1);
});
