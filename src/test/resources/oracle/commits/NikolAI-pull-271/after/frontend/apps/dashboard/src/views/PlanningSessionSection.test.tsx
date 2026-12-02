// AI contribution: 50%
/** The planning page's Planning sessions section (US-21.1, #246), with only `fetch` mocked. */

import { act, fireEvent, render, screen, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
const VIEWER_ID = "44444444-4444-4444-4444-444444444444";
const OPTIONS_PATH = `teams/${TEAM.id}/planning/sessions/options`;
const PLANNING_SESSIONS_PATH = `repos/${REPO}/planning/sessions`;
const PLANNING_SESSION_PATH = `${PLANNING_SESSIONS_PATH}/${ID}`;
const READ_ONLY = { ...PLANNING, can_plan: false };
const NO_REQUIREMENTS =
  "This course has no project requirements yet, so the questions can't check the plan against them.";
const PLANNING_SESSION_SUMMARY = {
  planning_session_id: ID,
  repository: REPO,
  status: "interviewing",
  driver: { id: "44444444-4444-4444-8444-444444444444", login: "alice" },
  milestone: { number: 3, title: "Iteration 3", due_on: null },
  updated_at: "2026-11-26T12:00:00Z",
};

type Route = (init: RequestInit | undefined) => Response;

function options(body: object = {}) {
  const extra = body as {
    issues?: object[];
    planning_sessions?: object[];
    has_project_requirements?: boolean;
    more?: boolean;
  };
  return {
    has_project_requirements: extra.has_project_requirements ?? true,
    planning_sessions: extra.planning_sessions ?? [],
    repositories: [
      {
        full_name: REPO,
        status: "listed",
        more: extra.more ?? false,
        all_url: `https://github.com/${REPO}/issues?q=is%3Aissue+is%3Aopen+label%3Abrainstorm`,
        milestones: [{ number: 3, title: "Iteration 3", due_on: null }],
        brainstorm_issues: [
          {
            number: 21,
            title: "Dark mode",
            url: `https://github.com/${REPO}/issues/21`,
            planning_session_id: null,
          },
          ...(extra.issues ?? []),
        ],
      },
    ],
  };
}

const taken = {
  number: 25,
  title: "Export to CSV",
  url: `https://github.com/${REPO}/issues/25`,
  planning_session_id: ID,
};

function question(id: string, text: string, options: string[], recommended: number) {
  return { id, text, options, recommended, other_index: options.length + 1 };
}

const QUESTIONS = [
  question("11111111-1111-4111-8111-111111111111", "Which screen?", ["Wizard", "Form"], 1),
  question("22222222-2222-4222-8222-222222222222", "Who may edit?", ["Owner", "Anyone"], 2),
];

function round(body: object = {}) {
  return {
    number: 1,
    status: "completed",
    failure_code: null,
    failure_reason: null,
    questions: QUESTIONS,
    answers: [],
    ...body,
  };
}

function planningSession(
  body: { round?: object; rounds?: object[] } & Record<string, unknown> = {},
) {
  const current = body.round ?? round();
  return {
    planning_session_id: ID,
    status: "interviewing",
    driver: { id: "44444444-4444-4444-8444-444444444444", login: "alice" },
    milestone: { number: 3, title: "Iteration 3", due_on: null },
    issues: [{ number: 21, title: "Dark mode", url: `https://github.com/${REPO}/issues/21` }],
    round: current,
    rounds: body.rounds ?? [current],
    ...body,
  };
}

const ANSWERED_ROUND = round({
  answers: [
    { question_id: QUESTIONS[0]?.id, answered_by: "alice", choice: 1, free_text: null },
    {
      question_id: QUESTIONS[1]?.id,
      answered_by: "alice",
      choice: null,
      free_text: "Only the product owner",
    },
  ],
});
const ANSWERED_SESSION = planningSession({ round: ANSWERED_ROUND, rounds: [ANSWERED_ROUND] });

/** Opens the planning page: each route answers by path after `/api/`, request body included. */
function open(routes: Record<string, Route>, page: object = PLANNING): Call[] {
  const calls: Call[] = [];
  const planned = {
    [`teams/${TEAM.id}/planning`]: () => json(200, page),
    [`teams/${TEAM.id}/planning/brainstorm`]: () =>
      json(200, { label: "brainstorm", repositories: [] }),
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
      viewerId={VIEWER_ID}
      back={null}
      onSignedOut={() => {}}
    />,
  );
  return calls;
}

async function section(): Promise<HTMLElement> {
  const heading = await screen.findByRole("heading", { name: "Planning sessions" });
  const card = heading.closest("section");
  if (!(card instanceof HTMLElement)) throw new Error("The heading has no card");
  return card;
}

function bodyOf(init: RequestInit | undefined): Record<string, unknown> {
  const body = init?.body;
  return JSON.parse(typeof body === "string" ? body : "{}") as Record<string, unknown>;
}

async function start(card: HTMLElement) {
  const milestone = await within(card).findByRole("combobox", { name: /Milestone for/ });
  fireEvent.change(milestone, { target: { value: "3" } });
  fireEvent.click(await within(card).findByRole("checkbox", { name: /#21 Dark mode/ }));
  fireEvent.click(within(card).getByRole("button", { name: "Start planning session" }));
}

it("starts from a milestone and an issue, then saves an option and an Other answer", async () => {
  open({
    [OPTIONS_PATH]: () => json(200, options()),
    [PLANNING_SESSIONS_PATH]: (init) => {
      expect(bodyOf(init)).toEqual({ milestone_number: 3, brainstorm_issue_numbers: [21] });
      return json(200, planningSession());
    },
    [`${PLANNING_SESSION_PATH}/rounds/1/answers`]: (init) => {
      expect(bodyOf(init)).toEqual({
        answers: [
          { question_id: QUESTIONS[0]?.id, choice: 1 },
          { question_id: QUESTIONS[1]?.id, free_text: "Only the product owner" },
        ],
      });
      return json(200, ANSWERED_SESSION);
    },
  });

  const card = await section();
  await start(card);
  expect(await within(card).findByText("Which screen?")).toBeDefined();
  expect(within(card).getAllByText("Recommended")).toHaveLength(2);

  fireEvent.click(within(card).getByRole("radio", { name: "Wizard" }));
  fireEvent.click(within(card).getByRole("radio", { name: `Other for ${QUESTIONS[1]?.text}` }));
  fireEvent.change(
    within(card).getByRole("textbox", { name: `Your answer to ${QUESTIONS[1]?.text}` }),
    {
      target: { value: "Only the product owner" },
    },
  );
  fireEvent.click(within(card).getByRole("button", { name: "Submit answers" }));

  expect(await within(card).findByText(/Only the product owner/)).toBeDefined();
  expect(within(card).getAllByText(/Answer from alice/)).toHaveLength(2);
});

it("names the planning session holding a taken issue and lets staff read it", async () => {
  open(
    {
      [OPTIONS_PATH]: () =>
        json(200, options({ issues: [taken], planning_sessions: [PLANNING_SESSION_SUMMARY] })),
      [PLANNING_SESSION_PATH]: () => json(200, planningSession()),
    },
    READ_ONLY,
  );

  const card = await section();
  expect(await within(card).findAllByText(new RegExp(ID.slice(0, 8)))).toHaveLength(3);
  expect(within(card).queryByRole("checkbox", { name: /Export to CSV/ })).toBeNull();
  expect(within(card).queryByRole("button", { name: /Take over planning session/ })).toBeNull();
  expect(within(card).queryByRole("button", { name: /Abandon planning session/ })).toBeNull();

  const openButtons = await within(card).findAllByRole("button", {
    name: `Open planning session ${ID.slice(0, 8)}`,
  });
  expect(openButtons).toHaveLength(2);
  fireEvent.click(openButtons[0] as HTMLElement);

  expect(await within(card).findByText("Which screen?")).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Submit answers/ })).toBeNull();
  expect(within(card).queryByRole("button", { name: /Ask next round/ })).toBeNull();
  expect(within(card).queryByRole("button", { name: /Start planning session/ })).toBeNull();
});

it("reloads the options after a brainstorm issue is taken", async () => {
  let takenByAnother = false;
  open({
    [OPTIONS_PATH]: () => json(200, options(takenByAnother ? { issues: [taken] } : {})),
    [PLANNING_SESSIONS_PATH]: () => {
      takenByAnother = true;
      return json(409, { detail: { code: "brainstorm_issue_taken", planning_session_id: ID } });
    },
  });

  const card = await section();
  await start(card);

  expect((await within(card).findByRole("alert")).textContent).toContain(
    "already in a planning session",
  );
  expect(
    await within(card).findByRole("button", { name: `Open planning session ${ID.slice(0, 8)}` }),
  ).toBeDefined();
  expect(within(card).queryByRole("checkbox", { name: /Export to CSV/ })).toBeNull();
});

it("links to GitHub when there are more brainstorm issues than the list shows", async () => {
  open({ [OPTIONS_PATH]: () => json(200, options({ more: true })) });

  const card = await section();
  const link = await within(card).findByRole("link", {
    name: "See all open brainstorm issues on GitHub",
  });

  expect(link.getAttribute("href")).toContain("label%3Abrainstorm");
});

it("polls a running round every 1.5 seconds and stops when it completes", async () => {
  let reads = 0;
  open({
    [OPTIONS_PATH]: () => json(200, options()),
    [PLANNING_SESSIONS_PATH]: () =>
      json(
        200,
        planningSession({ round: round({ status: "running", questions: [], answers: [] }) }),
      ),
    [PLANNING_SESSION_PATH]: () => {
      reads += 1;
      return json(200, planningSession());
    },
  });

  const card = await section();
  await start(card);
  expect(await within(card).findByText(/writing round 1 of this planning session/i)).toBeDefined();

  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 1600));
  });

  expect(await within(card).findByText("Which screen?")).toBeDefined();
  expect(reads).toBe(1);
  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 1600));
  });
  expect(reads).toBe(1);
});

it("retries a failed poll until the round settles", async () => {
  let reads = 0;
  open({
    [OPTIONS_PATH]: () => json(200, options()),
    [PLANNING_SESSIONS_PATH]: () =>
      json(
        200,
        planningSession({ round: round({ status: "running", questions: [], answers: [] }) }),
      ),
    [PLANNING_SESSION_PATH]: () => {
      reads += 1;
      return reads === 1
        ? json(503, { detail: "Service Unavailable" })
        : json(200, planningSession());
    },
  });

  const card = await section();
  await start(card);
  expect(await within(card).findByText(/writing round 1 of this planning session/i)).toBeDefined();

  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 1600));
  });
  expect(reads).toBe(1);
  expect(await within(card).findByText(/writing round 1 of this planning session/i)).toBeDefined();

  await act(async () => {
    await new Promise((resolve) => setTimeout(resolve, 1600));
  });
  expect(reads).toBe(2);
  expect(await within(card).findByText("Which screen?")).toBeDefined();
});

it("shows a stored failure reason and retries the round", async () => {
  open({
    [OPTIONS_PATH]: () => json(200, options()),
    [PLANNING_SESSIONS_PATH]: () =>
      json(
        200,
        planningSession({
          round: round({
            status: "failed",
            failure_code: "model_unavailable",
            failure_reason: "The model isn't available right now.",
            questions: [],
            answers: [],
          }),
        }),
      ),
    [`${PLANNING_SESSION_PATH}/rounds/1/retry`]: (init) => {
      expect(init?.method).toBe("POST");
      return json(200, planningSession({ round: round({ number: 2 }) }));
    },
  });

  const card = await section();
  await start(card);
  expect((await within(card).findByRole("alert")).textContent).toContain(
    "The model isn't available right now.",
  );

  fireEvent.click(within(card).getByRole("button", { name: /Try writing this round again/ }));

  expect(await within(card).findByText("Which screen?")).toBeDefined();
});

it("warns before starting when there are no project requirements, then still starts", async () => {
  open({
    [OPTIONS_PATH]: () => json(200, options({ has_project_requirements: false })),
    [PLANNING_SESSIONS_PATH]: () => json(200, planningSession()),
  });

  const card = await section();
  expect(await within(card).findByText(NO_REQUIREMENTS)).toBeDefined();

  await start(card);

  expect(await within(card).findByText("Which screen?")).toBeDefined();
});

it("explains when there is no milestone or brainstorm issue to plan from", async () => {
  open({
    [OPTIONS_PATH]: () =>
      json(200, {
        has_project_requirements: true,
        planning_sessions: [],
        repositories: [
          {
            full_name: REPO,
            status: "listed",
            milestones: [],
            brainstorm_issues: [],
            more: false,
            all_url: `https://github.com/${REPO}/issues?q=is%3Aissue+is%3Aopen+label%3Abrainstorm`,
          },
        ],
      }),
  });

  const card = await section();

  expect(await within(card).findByText(/no open milestone/i)).toBeDefined();
  expect(within(card).getByText(/no open brainstorm issue/i)).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Start planning session/ })).toBeNull();
});
