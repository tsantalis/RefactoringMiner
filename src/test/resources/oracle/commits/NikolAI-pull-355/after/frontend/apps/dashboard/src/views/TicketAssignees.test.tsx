// AI contribution: 50%
/**
 * Suggested assignees and the capacity warning in the ticket review and after creation (#251),
 * with only `fetch` mocked. Nothing reaches GitHub until a student clicks "Apply".
 */

import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
const SESSION_PATH = `repos/${REPO}/planning/sessions/${ID}`;
const ASSIGNEES_PATH = `${SESSION_PATH}/tickets/assignees`;
const DRIVER = { id: "44444444-4444-4444-8444-444444444444", login: "alice" };
const AVAILABILITY_PATH = `teams/${TEAM.id}/availability`;
const MILESTONE = { number: 3, title: "Iteration 3", due_on: null };
const ROUND = { number: 1, status: "completed", questions: [], answers: [] };

function story(key: string, name: string, assignee: string | null) {
  return {
    key,
    name,
    story: `As a student, I want ${name}, so that we plan.`,
    acceptance_criteria: [`${name} works`],
    effort: 3,
    challenge: 2,
    blocked_by: [],
    tasks: [{ key: `${key}-t0`, title: `Build ${name}`, ideal_hours: 4 }],
    milestone_number: 3,
    label: "dashboard",
    assignee,
  };
}

function view(status: string, stories: object[]) {
  const created = status === "tickets_created";
  return {
    planning_session_id: ID,
    status,
    driver: DRIVER,
    milestone: MILESTONE,
    issues: [],
    round: ROUND,
    rounds: [ROUND],
    spec: null,
    tickets: {
      status: "completed",
      stories,
      revision: 1,
      creating: false,
      issues: created
        ? [
            { key: "S1", number: 91, url: "https://github.com/x/1" },
            { key: "S2", number: 93, url: "https://github.com/x/2" },
          ]
        : [],
    },
  };
}

function suggestions(change: object = {}) {
  return {
    revision: 1,
    stories: [
      { key: "S1", suggested: "carol", assignees: [], flag: null, capacity_unknown: false },
      { key: "S2", suggested: "alice", assignees: [], flag: null, capacity_unknown: false },
    ],
    overloaded: [
      { login: "carol", milestone_number: 3, work_hours: 6, capacity_hours: 4.5 },
      { login: "alice", milestone_number: 3, work_hours: 3, capacity_hours: 2 },
    ],
    shortfall_hours: 2.5,
    no_availability: ["dave"],
    undated_milestones: [],
    ...change,
  };
}

const FLAGGED = suggestions({
  stories: [
    { key: "S1", suggested: null, assignees: ["carol"], flag: null, capacity_unknown: false },
    {
      key: "S2",
      suggested: "carol",
      assignees: ["alice"],
      flag: "over_capacity",
      capacity_unknown: false,
    },
  ],
  overloaded: [{ login: "alice", milestone_number: 3, work_hours: 4, capacity_hours: 2 }],
  shortfall_hours: 2,
  no_availability: [],
});

type Route = (init: RequestInit | undefined) => Response;

function open(status: string, stories: object[], routes: Record<string, Route>, canPlan = true) {
  const calls: Call[] = [];
  const summary = { planning_session_id: ID, repository: REPO, status, driver: DRIVER };
  const planned: Record<string, Route> = {
    [`teams/${TEAM.id}/planning`]: () => json(200, { ...PLANNING, can_plan: canPlan }),
    [`teams/${TEAM.id}/planning/brainstorm`]: () =>
      json(200, { label: "brainstorm", repositories: [] }),
    [`teams/${TEAM.id}/planning/sessions/options`]: () =>
      json(200, {
        has_project_requirements: true,
        planning_sessions: [
          { ...summary, milestone: MILESTONE, updated_at: "2026-11-29T12:00:00Z" },
        ],
        repositories: [],
      }),
    [`${SESSION_PATH}/tickets/choices`]: () =>
      json(200, { milestones: [MILESTONE], labels: ["dashboard"], assignees: ["alice", "carol"] }),
    [SESSION_PATH]: () => json(200, view(status, stories)),
    [`${AVAILABILITY_PATH}?time_zone=UTC`]: () =>
      json(200, { time_zone: "UTC", members: [], best_meeting_time: null }),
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
      timeZone="UTC"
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
    (call) =>
      call.url === `https://api.test/api/${path}` && (call.init?.method ?? "GET") === method,
  );
}

const DRAFT = [story("S1", "Ideas page", null), story("S2", "Export", null)];
const CREATED = [story("S1", "Ideas page", "carol"), story("S2", "Export", "alice")];

it("suggests an assignee for each story and warns who is overloaded, by how much", async () => {
  const calls = open("tickets_draft", DRAFT, { [ASSIGNEES_PATH]: () => json(200, suggestions()) });
  const card = await openSession();

  const warning = await within(card).findByRole("alert", { name: "Capacity warning" });
  expect(warning.textContent).toMatch(/carol \(6 h of 4\.5 h\), alice \(3 h of 2 h\)/);
  expect(warning.textContent).toMatch(/2\.5 h more work than time/);
  expect(warning.textContent).toMatch(/dave hasn't entered availability/);
  expect(within(card).getByText("Suggested: carol")).toBeDefined();

  fireEvent.click(within(card).getByRole("button", { name: "Use the suggestion for Ideas page" }));

  const faces = within(card).getByRole("group", { name: "Assignee of Ideas page" });
  const carol = await within(faces).findByRole("button", { name: "carol" });
  expect(carol.getAttribute("aria-pressed")).toBe("true");
  expect(carol.title).toBe("carol (suggested)");
  expect(within(faces).getByRole("button", { name: "alice" }).title).toBe("alice");
  expect(sent(calls, ASSIGNEES_PATH, "POST")).toHaveLength(0);
});

it("says unsaved edits aren't in the suggestions yet", async () => {
  open("tickets_draft", DRAFT, { [ASSIGNEES_PATH]: () => json(200, suggestions()) });
  const card = await openSession();
  const name = await within(card).findByRole("textbox", { name: "Name of story 2" });

  fireEvent.change(name, { target: { value: "Export the plan" } });

  const note = await within(card).findByText("Save to update the suggestions and the warning.");
  // Below the list, so it never moves the cards.
  expect(name.compareDocumentPosition(note) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
});

it("marks a student as overloaded only once the stories they were given exceed their time", async () => {
  // Alice has 4.5 h, and the server counts the 8 h it suggests to her; each story takes 4 h.
  const overloaded = [{ login: "alice", milestone_number: 3, work_hours: 8, capacity_hours: 4.5 }];
  open("tickets_draft", DRAFT, { [ASSIGNEES_PATH]: () => json(200, suggestions({ overloaded })) });
  const card = await openSession();
  await within(card).findByRole("alert", { name: "Capacity warning" });
  const workload = await within(card).findByRole("list", { name: "Team workload" });
  const alice = within(workload).getByText("alice").closest("li");
  const give = (name: string) => {
    const faces = within(card).getByRole("group", { name: `Assignee of ${name}` });
    fireEvent.click(within(faces).getByRole("button", { name: "alice" }));
  };

  expect(alice?.className).toBe("");
  give("Ideas page");
  expect(alice?.className).toBe("");
  give("Export");
  expect(alice?.className).toBe("over");
});

it("offers no suggestion to use while the team's students can't be read", async () => {
  open("tickets_draft", DRAFT, {
    [ASSIGNEES_PATH]: () => json(200, suggestions()),
    [`${SESSION_PATH}/tickets/choices`]: () => json(503, { detail: "GitHub is down" }),
  });
  const card = await openSession();

  expect(await within(card).findByText("Suggested: carol")).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Use the suggestion/ })).toBeNull();
});

it("flags a created story and reassigns it on GitHub only after the click", async () => {
  const applied = suggestions({
    ...FLAGGED,
    stories: [
      FLAGGED.stories[0],
      { key: "S2", suggested: null, assignees: ["carol"], flag: null, capacity_unknown: false },
    ],
    overloaded: [],
    shortfall_hours: 0,
  });
  const calls = open("tickets_created", CREATED, {
    [ASSIGNEES_PATH]: (init) => json(200, init?.method === "POST" ? applied : FLAGGED),
  });
  const card = await openSession();

  const issues = await within(card).findByRole("listitem", { name: "Issues of Export" });
  expect(
    await within(issues).findByText(/alice no longer has the time for this story/),
  ).toBeDefined();
  expect(sent(calls, ASSIGNEES_PATH, "POST")).toHaveLength(0);

  fireEvent.click(within(issues).getByRole("button", { name: "Assign Export to carol" }));

  await waitFor(() => {
    expect(within(issues).queryByText(/no longer has the time/)).toBeNull();
  });
  const body = sent(calls, ASSIGNEES_PATH, "POST")[0]?.init?.body;
  if (typeof body !== "string") throw new Error("No suggestion was applied");
  expect(JSON.parse(body)).toEqual({ story: "S2", assignee: "carol" });
  expect(within(issues).getByText(/Assigned to carol/)).toBeDefined();
});

it("reads the suggestions again when a student saves their availability", async () => {
  const calls = open("tickets_created", CREATED, {
    [ASSIGNEES_PATH]: () => json(200, FLAGGED),
    [`${AVAILABILITY_PATH}/${DRIVER.id}`]: () =>
      json(200, {
        user_id: DRIVER.id,
        github_login: "alice",
        display_name: null,
        availability: null,
      }),
    [`${AVAILABILITY_PATH}?time_zone=UTC`]: () =>
      json(200, {
        time_zone: "UTC",
        members: [
          { user_id: DRIVER.id, github_login: "alice", display_name: null, availability: null },
        ],
        best_meeting_time: null,
      }),
  });
  await openSession();
  await screen.findByText(/alice no longer has the time/);
  const before = sent(calls, ASSIGNEES_PATH, "GET").length;

  fireEvent.click(await screen.findByText("Save my week", { selector: "button" }));

  await waitFor(() => {
    expect(sent(calls, ASSIGNEES_PATH, "GET").length).toBe(before + 1);
  });
});

it("shows why a suggestion couldn't be applied and reads the new one", async () => {
  const calls = open("tickets_created", CREATED, {
    [ASSIGNEES_PATH]: (init) =>
      init?.method === "POST"
        ? json(409, { detail: { code: "suggestion_changed", story: "S2" } })
        : json(200, FLAGGED),
  });
  const card = await openSession();
  const issues = await within(card).findByRole("listitem", { name: "Issues of Export" });

  fireEvent.click(await within(issues).findByRole("button", { name: "Assign Export to carol" }));

  expect(await within(card).findByText(/The suggestion changed/)).toBeDefined();
  await waitFor(() => {
    expect(sent(calls, ASSIGNEES_PATH, "GET")).toHaveLength(2);
  });
});

it("lets staff read the warning and flags with no button that changes anything", async () => {
  open("tickets_created", CREATED, { [ASSIGNEES_PATH]: () => json(200, FLAGGED) }, false);
  const card = await openSession();

  expect(await within(card).findByRole("alert", { name: "Capacity warning" })).toBeDefined();
  expect(within(card).getByText(/alice no longer has the time/)).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Assign Export/ })).toBeNull();
});

it("says the suggestions couldn't be read when GitHub is down", async () => {
  open("tickets_draft", DRAFT, {
    [ASSIGNEES_PATH]: () => json(503, { detail: { code: "github_unavailable" } }),
  });
  const card = await openSession();

  expect(await within(card).findByText(/couldn't read the suggested assignees/)).toBeDefined();
});

it("explains a story that gets no suggestion because its milestone is unknown", async () => {
  const unknown = suggestions({
    stories: [
      { key: "S1", suggested: "carol", assignees: [], flag: null, capacity_unknown: false },
      { key: "S2", suggested: null, assignees: [], flag: null, capacity_unknown: true },
    ],
  });
  open("tickets_draft", DRAFT, { [ASSIGNEES_PATH]: () => json(200, unknown) });
  const card = await openSession();

  expect(await within(card).findByText(/No suggestion: its milestone/)).toBeDefined();
});
