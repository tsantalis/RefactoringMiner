// AI contribution: 50%
/**
 * The planning page's User stories card (#252): a milestone's stories, "Fill in" for their empty
 * estimates in a table the student edits, and the confirm that writes them, with only `fetch`
 * mocked.
 */

import { fireEvent, render, screen, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const STORIES_PATH = `repos/${REPO}/planning/milestones/3/stories`;
const FILL_IN_PATH = `repos/${REPO}/planning/stories/4/fill-in`;
const CONFIRM_PATH = `${FILL_IN_PATH}/confirm`;
const TASK = "4.2 Show who wrote each idea";
const NOTHING = { story_points: null, priority: null, risk: null, tasks: [] };
const SUGGESTION = {
  story_points: 5,
  priority: null,
  risk: "Medium",
  tasks: [{ text: TASK, ideal_hours: 2 }],
};

const OPTIONS = {
  has_project_requirements: true,
  planning_sessions: [],
  repositories: [
    {
      full_name: REPO,
      status: "listed",
      milestones: [{ number: 3, title: "Iteration 3", due_on: null }],
      brainstorm_issues: [],
      more: false,
      all_url: `https://github.com/${REPO}/issues`,
    },
  ],
};

function story(fillIn: object | null, change: object = {}) {
  return {
    number: 4,
    title: "US-4: Ideas page",
    url: `https://github.com/${REPO}/issues/4`,
    state: "open",
    estimates: {
      story_points: null,
      priority: "High",
      risk: null,
      tasks: [
        { text: "4.1 List the ideas", ideal_time: "3h" },
        { text: TASK, ideal_time: null },
      ],
    },
    empty: {
      story_points: true,
      priority: false,
      risk: true,
      tasks: [TASK],
      tasks_too_long: false,
    },
    fill_in: fillIn,
    ...change,
  };
}

function fillIn(status: string, change: object = {}) {
  return {
    status,
    failure_code: null,
    failure_reason: null,
    suggestion: SUGGESTION,
    written: null,
    kept: null,
    ...change,
  };
}

type Route = (init: RequestInit | undefined) => Response;

function open(routes: Record<string, Route>, canPlan = true): Call[] {
  const calls: Call[] = [];
  const planned: Record<string, Route> = {
    [`teams/${TEAM.id}/planning`]: () => json(200, { ...PLANNING, can_plan: canPlan }),
    [`teams/${TEAM.id}/planning/brainstorm`]: () =>
      json(200, { label: "brainstorm", repositories: [] }),
    [`teams/${TEAM.id}/planning/sessions/options`]: () => json(200, OPTIONS),
    [STORIES_PATH]: () => json(200, { stories: [story(null)] }),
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
      viewerId="44444444-4444-4444-8444-444444444444"
      back={null}
      onSignedOut={() => {}}
    />,
  );
  return calls;
}

/** The User stories card, with milestone #3 of the repository picked. */
async function pickMilestone(): Promise<HTMLElement> {
  const heading = await screen.findByRole("heading", { name: "User stories" });
  const card = heading.closest("section");
  if (!(card instanceof HTMLElement)) throw new Error("The heading has no card");
  const select = await within(card).findByRole("combobox", { name: "Milestone of the stories" });
  fireEvent.change(select, { target: { value: `${REPO}#3` } });
  await within(card).findByRole("link", { name: "#4 US-4: Ideas page" });
  return card;
}

function sentBody(calls: Call[], path: string): unknown {
  const call = calls.find((each) => each.url === `https://api.test/api/${path}`);
  if (typeof call?.init?.body !== "string") throw new Error(`Nothing was sent to ${path}`);
  return JSON.parse(call.init.body);
}

it("lists the milestone's stories, suggests the empty fields and writes what the student confirms", async () => {
  const written = fillIn("written", {
    written: { ...SUGGESTION, story_points: 8 },
    kept: NOTHING,
  });
  const calls = open({
    [FILL_IN_PATH]: () => json(200, story(fillIn("completed"))),
    [CONFIRM_PATH]: () => json(200, story(written)),
  });
  const card = await pickMilestone();
  expect(
    within(card).getByText(/Story points: not set · Priority: High · Risk: not set/),
  ).toBeDefined();

  fireEvent.click(within(card).getByRole("button", { name: "Fill in US-4: Ideas page" }));
  const points = await within(card).findByRole<HTMLInputElement>("spinbutton", {
    name: "Story points",
  });
  expect(points.value).toBe("5");
  expect(within(card).queryByRole("combobox", { name: "Priority" })).toBeNull();
  const risk = within(card).getByRole<HTMLSelectElement>("combobox", { name: "Risk" });
  expect(risk.value).toBe("Medium");
  fireEvent.change(points, { target: { value: "8" } });
  fireEvent.click(within(card).getByRole("button", { name: "Write to GitHub" }));

  expect(await within(card).findByText(/Written to GitHub/)).toBeDefined();
  expect(sentBody(calls, CONFIRM_PATH)).toEqual({
    story_points: 8,
    priority: null,
    risk: "Medium",
    tasks: [{ text: TASK, ideal_hours: 2 }],
  });
});

it("shows why NikolAI couldn't suggest values, and offers no write", async () => {
  const reason = "The AI model couldn't be reached. Try again later.";
  open({
    [FILL_IN_PATH]: () =>
      json(
        200,
        story(
          fillIn("failed", {
            failure_code: "model_unavailable",
            failure_reason: reason,
            suggestion: null,
          }),
        ),
      ),
  });
  const card = await pickMilestone();

  fireEvent.click(within(card).getByRole("button", { name: "Fill in US-4: Ideas page" }));

  expect((await within(card).findByRole("alert")).textContent).toContain(reason);
  expect(within(card).queryByRole("button", { name: "Write to GitHub" })).toBeNull();
});

it("lets staff read the stories without filling any in", async () => {
  open({}, false);
  const card = await pickMilestone();

  const button = within(card).getByRole<HTMLButtonElement>("button", {
    name: "Fill in US-4: Ideas page",
  });

  expect(button.disabled).toBe(true);
});

it("leaves a cleared value out of the write, and won't write a table with nothing left", async () => {
  const calls = open({
    [FILL_IN_PATH]: () => json(200, story(fillIn("completed"))),
    [CONFIRM_PATH]: () => json(200, story(fillIn("written", { written: NOTHING, kept: NOTHING }))),
  });
  const card = await pickMilestone();
  fireEvent.click(within(card).getByRole("button", { name: "Fill in US-4: Ideas page" }));
  const points = await within(card).findByRole("spinbutton", { name: "Story points" });
  const write = within(card).getByRole<HTMLButtonElement>("button", { name: "Write to GitHub" });

  fireEvent.change(within(card).getByRole("combobox", { name: "Risk" }), { target: { value: "" } });
  fireEvent.change(
    within(card).getByRole("spinbutton", { name: `Ideal hours of task 1, ${TASK}` }),
    {
      target: { value: "" },
    },
  );
  fireEvent.change(points, { target: { value: "" } });

  expect(write.disabled).toBe(true);
  expect(within(card).getByText("Choose at least one value to write.")).toBeDefined();
  fireEvent.change(points, { target: { value: "3" } });
  fireEvent.click(write);

  expect(await within(card).findByText(/Nothing was written/)).toBeDefined();
  expect(sentBody(calls, CONFIRM_PATH)).toEqual({
    story_points: 3,
    priority: null,
    risk: null,
    tasks: [],
  });
});

it("says a task is too long to suggest a time for, not that every estimate is filled in", async () => {
  const longTask = { text: `Build ${"the page ".repeat(60)}`, ideal_time: null };
  const tooLong = story(null, {
    estimates: { story_points: "3", priority: "Low", risk: "Low", tasks: [longTask] },
    empty: { story_points: false, priority: false, risk: false, tasks: [], tasks_too_long: true },
  });
  open({ [STORIES_PATH]: () => json(200, { stories: [tooLong] }) });

  const card = await pickMilestone();

  expect(within(card).getByText(/too long for NikolAI to suggest one/)).toBeDefined();
  expect(within(card).queryByText("Every estimate is filled in.")).toBeNull();
});

it("keeps a separate time for each of two tasks with the same name", async () => {
  const twice = {
    ...SUGGESTION,
    tasks: [
      { text: "Write tests", ideal_hours: 2 },
      { text: "Write tests", ideal_hours: 3 },
    ],
  };
  const calls = open({
    [FILL_IN_PATH]: () => json(200, story(fillIn("completed", { suggestion: twice }))),
    [CONFIRM_PATH]: () => json(200, story(fillIn("written", { written: twice, kept: NOTHING }))),
  });
  const card = await pickMilestone();
  fireEvent.click(within(card).getByRole("button", { name: "Fill in US-4: Ideas page" }));
  const second = (await within(card).findAllByRole("spinbutton", { name: /Write tests/ }))[1];
  if (second === undefined) throw new Error("The second task has no hours box");

  fireEvent.change(second, { target: { value: "5" } });
  fireEvent.click(within(card).getByRole("button", { name: "Write to GitHub" }));

  expect(await within(card).findByText(/Written to GitHub/)).toBeDefined();
  expect(sentBody(calls, CONFIRM_PATH)).toMatchObject({
    tasks: [
      { text: "Write tests", ideal_hours: 2 },
      { text: "Write tests", ideal_hours: 5 },
    ],
  });
});

it("says when GitHub couldn't be read for a repository's milestones, and tries again", async () => {
  const optionsPath = `teams/${TEAM.id}/planning/sessions/options`;
  const failed = { ...OPTIONS.repositories[0], status: "failed", milestones: [] };
  let githubBack = false;
  open({
    [optionsPath]: () => json(200, githubBack ? OPTIONS : { ...OPTIONS, repositories: [failed] }),
  });
  const heading = await screen.findByRole("heading", { name: "User stories" });
  const card = heading.closest("section");
  if (!(card instanceof HTMLElement)) throw new Error("The heading has no card");

  expect((await within(card).findByRole("alert")).textContent).toContain(
    `NikolAI couldn't read the milestones of ${REPO} from GitHub.`,
  );
  expect(within(card).queryByText(/no open milestone/)).toBeNull();
  githubBack = true;
  fireEvent.click(within(card).getByRole("button", { name: "Try again" }));

  expect(
    await within(card).findByRole("combobox", { name: "Milestone of the stories" }),
  ).toBeDefined();
});

const BOARD_URL = "https://github.com/orgs/Pixel-Org/projects/2";

/** Story #4 after a confirm that wrote story points 8 and risk Medium, with `board` (#253). */
function writtenWithBoard(board: object | null) {
  const written = { ...NOTHING, story_points: 8, risk: "Medium" };
  return story(fillIn("written", { written, kept: NOTHING, board }));
}

it("says which board got the values when NikolAI could set them", async () => {
  const board = {
    boards: [
      { title: "Pixel planning", url: BOARD_URL, written: ["story_points", "risk"], kept: [] },
    ],
    to_copy: NOTHING,
    reason: null,
  };
  open({ [STORIES_PATH]: () => json(200, { stories: [writtenWithBoard(board)] }) });
  const card = await pickMilestone();

  const link = within(card).getByRole("link", { name: "Pixel planning" });
  expect(link.getAttribute("href")).toBe(BOARD_URL);
  expect(link.closest("p")?.textContent).toBe(
    "Set on the board Pixel planning: story points, risk.",
  );
  expect(within(card).queryByRole("region", { name: "Values to copy onto the board" })).toBeNull();
});

it("shows the values to copy when NikolAI can't reach the story's board", async () => {
  const board = {
    boards: [],
    to_copy: { ...NOTHING, story_points: 8, risk: "Medium" },
    reason: "no_board",
  };
  open({ [STORIES_PATH]: () => json(200, { stories: [writtenWithBoard(board)] }) });
  const card = await pickMilestone();

  const copy = within(card).getByRole("region", { name: "Values to copy onto the board" });
  expect(copy.textContent).toContain("NikolAI can't reach a Projects board this story is on");
  expect(within(copy).getByText("Story points").nextElementSibling?.textContent).toBe("8");
  expect(within(copy).getByText("Risk").nextElementSibling?.textContent).toBe("Medium");
  expect(within(copy).queryByText("Priority")).toBeNull();
});

it("shows what a board kept and what GitHub refused to set", async () => {
  const board = {
    boards: [{ title: "Pixel planning", url: BOARD_URL, written: [], kept: ["risk"] }],
    to_copy: { ...NOTHING, story_points: 8 },
    reason: "failed",
  };
  open({ [STORIES_PATH]: () => json(200, { stories: [writtenWithBoard(board)] }) });
  const card = await pickMilestone();

  expect(
    within(card).getByText("Left as the board Pixel planning had them: risk.", { exact: false }),
  ).toBeDefined();
  const copy = within(card).getByRole("region", { name: "Values to copy onto the board" });
  expect(copy.textContent).toContain("GitHub didn't let NikolAI set");
  expect(within(copy).getByText("Story points").nextElementSibling?.textContent).toBe("8");
});

it("says nothing about a board for a story written before boards were set", async () => {
  open({ [STORIES_PATH]: () => json(200, { stories: [writtenWithBoard(null)] }) });
  const card = await pickMilestone();

  expect(within(card).getByText(/Written to GitHub/)).toBeDefined();
  expect(within(card).queryByText(/board/)).toBeNull();
});

it("says the story isn't on a board when it is on none", async () => {
  const board = { boards: [], to_copy: { ...NOTHING, risk: "Medium" }, reason: "not_on_board" };
  open({ [STORIES_PATH]: () => json(200, { stories: [writtenWithBoard(board)] }) });
  const card = await pickMilestone();

  const copy = within(card).getByRole("region", { name: "Values to copy onto the board" });
  expect(copy.textContent).toContain("This story isn't on a Projects board.");
  expect(copy.textContent).not.toContain("can't reach");
});
