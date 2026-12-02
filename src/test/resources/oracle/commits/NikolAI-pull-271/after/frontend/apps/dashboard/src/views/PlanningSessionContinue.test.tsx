// AI contribution: 50%
/** Continuing, sharing and abandoning a planning session (#247), with only `fetch` mocked. */

import { fireEvent, render, screen, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const ID = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa";
const VIEWER_ID = "55555555-5555-4555-8555-555555555555";
const OPTIONS_PATH = `teams/${TEAM.id}/planning/sessions/options`;
const PLANNING_SESSIONS_PATH = `repos/${REPO}/planning/sessions`;
const PLANNING_SESSION_PATH = `${PLANNING_SESSIONS_PATH}/${ID}`;
const DRIVER = { id: "44444444-4444-4444-8444-444444444444", login: "alice" };

type Route = (init: RequestInit | undefined) => Response;

function options() {
  return {
    has_project_requirements: true,
    planning_sessions: [
      {
        planning_session_id: ID,
        repository: REPO,
        status: "interviewing",
        driver: DRIVER,
        milestone: { number: 3, title: "Iteration 3", due_on: null },
        updated_at: "2026-11-26T12:00:00Z",
      },
    ],
    repositories: [
      {
        full_name: REPO,
        status: "listed",
        more: false,
        all_url: `https://github.com/${REPO}/issues?q=label%3Abrainstorm`,
        milestones: [{ number: 3, title: "Iteration 3", due_on: null }],
        brainstorm_issues: [
          {
            number: 21,
            title: "Dark mode",
            url: `https://github.com/${REPO}/issues/21`,
            planning_session_id: null,
          },
        ],
      },
    ],
  };
}

function optionsWithStatus(status: string) {
  const list = options();
  return {
    ...list,
    planning_sessions: list.planning_sessions.map((planningSession) => ({
      ...planningSession,
      status,
    })),
  };
}

const QUESTION = {
  id: "11111111-1111-4111-8111-111111111111",
  text: "Which screen?",
  options: ["Wizard", "Form"],
  recommended: 1,
  other_index: 3,
};

function round(body: object = {}) {
  return {
    number: 1,
    status: "completed",
    failure_code: null,
    failure_reason: null,
    questions: [QUESTION],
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
    driver: DRIVER,
    milestone: { number: 3, title: "Iteration 3", due_on: null },
    issues: [{ number: 21, title: "Dark mode", url: `https://github.com/${REPO}/issues/21` }],
    round: current,
    rounds: body.rounds ?? [current],
    ...body,
  };
}

function open(routes: Record<string, Route>, viewerId = VIEWER_ID): Call[] {
  const calls: Call[] = [];
  const planned = {
    [`teams/${TEAM.id}/planning`]: () => json(200, PLANNING),
    [`teams/${TEAM.id}/planning/brainstorm`]: () =>
      json(200, { label: "brainstorm", repositories: [] }),
    [OPTIONS_PATH]: () => json(200, options()),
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
      viewerId={viewerId}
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

async function startAndAnswer(card: HTMLElement) {
  const milestone = await within(card).findByRole("combobox", { name: /Milestone for/ });
  fireEvent.change(milestone, { target: { value: "3" } });
  fireEvent.click(within(card).getByRole("checkbox", { name: /#21 Dark mode/ }));
  fireEvent.click(within(card).getByRole("button", { name: "Start planning session" }));
  expect(await within(card).findByText("Which screen?")).toBeDefined();
  fireEvent.click(within(card).getByRole("radio", { name: "Wizard" }));
  fireEvent.click(within(card).getByRole("button", { name: "Submit answers" }));
  expect(await within(card).findByText(/Answer from alice/)).toBeDefined();
}

function answeredPlanningSession() {
  const answered = round({
    answers: [{ question_id: QUESTION.id, answered_by: "alice", choice: 1, free_text: null }],
  });
  return planningSession({ round: answered, rounds: [answered] });
}

it("lists a planning session with its milestone, driver and state, then opens it", async () => {
  open({ [PLANNING_SESSION_PATH]: () => json(200, planningSession()) });

  const card = await section();
  const row = await within(card).findByText(/Driven by alice · Interviewing/);
  expect(row.textContent).toContain("Iteration 3");
  expect(row.textContent).toContain(REPO);

  fireEvent.click(
    within(card).getByRole("button", { name: `Open planning session ${ID.slice(0, 8)}` }),
  );

  expect(await within(card).findByText("Which screen?")).toBeDefined();
});

it("asks the next round, says when the interview ends and refreshes the list", async () => {
  let continued = 0;
  let status = "interviewing";
  open({
    [OPTIONS_PATH]: () => json(200, optionsWithStatus(status)),
    [PLANNING_SESSIONS_PATH]: () => json(200, planningSession()),
    [`${PLANNING_SESSION_PATH}/rounds/1/answers`]: () => json(200, answeredPlanningSession()),
    [`${PLANNING_SESSION_PATH}/rounds/next`]: (init) => {
      continued += 1;
      expect(init?.method).toBe("POST");
      const answered = round({
        answers: [{ question_id: QUESTION.id, answered_by: "alice", choice: 1, free_text: null }],
      });
      const done = round({ number: 2, questions: [], answers: [] });
      status = "writing_spec";
      return json(200, planningSession({ status, round: done, rounds: [answered, done] }));
    },
  });

  const card = await section();
  await startAndAnswer(card);

  fireEvent.click(within(card).getByRole("button", { name: "Ask next round" }));

  expect(await within(card).findByText(/no more questions/i)).toBeDefined();
  expect(continued).toBe(1);
  expect(within(card).queryByRole("button", { name: "Ask next round" })).toBeNull();

  fireEvent.click(within(card).getByRole("button", { name: "Back to planning options" }));
  expect(await within(card).findByText(/Driven by alice · Writing spec/)).toBeDefined();
});

it("keeps earlier answers visible after the next round starts", async () => {
  const answered = round({
    answers: [{ question_id: QUESTION.id, answered_by: "alice", choice: 1, free_text: null }],
  });
  const secondQuestion = {
    id: "22222222-2222-4222-8222-222222222222",
    text: "What should be left out?",
    options: ["Nothing", "Avatars"],
    recommended: 1,
    other_index: 3,
  };
  const next = round({ number: 2, questions: [secondQuestion] });
  open({
    [PLANNING_SESSIONS_PATH]: () => json(200, planningSession()),
    [`${PLANNING_SESSION_PATH}/rounds/1/answers`]: () =>
      json(200, planningSession({ round: answered, rounds: [answered] })),
    [`${PLANNING_SESSION_PATH}/rounds/next`]: () =>
      json(200, planningSession({ round: next, rounds: [answered, next] })),
  });

  const card = await section();
  await startAndAnswer(card);

  fireEvent.click(within(card).getByRole("button", { name: "Ask next round" }));

  expect(await within(card).findByText("What should be left out?")).toBeDefined();
  expect(within(card).getByText(/Answer from alice/)).toBeDefined();
  expect(within(card).getByText("Which screen?")).toBeDefined();
});

it("explains when the next round is refused because a question is unanswered", async () => {
  open({
    [PLANNING_SESSIONS_PATH]: () => json(200, planningSession()),
    [`${PLANNING_SESSION_PATH}/rounds/next`]: () =>
      json(409, { detail: { code: "round_not_answered" } }),
  });

  const card = await section();
  const milestone = await within(card).findByRole("combobox", { name: /Milestone for/ });
  fireEvent.change(milestone, { target: { value: "3" } });
  fireEvent.click(within(card).getByRole("checkbox", { name: /#21 Dark mode/ }));
  fireEvent.click(within(card).getByRole("button", { name: "Start planning session" }));
  expect(await within(card).findByText("Which screen?")).toBeDefined();

  fireEvent.click(within(card).getByRole("button", { name: "Ask next round" }));

  expect((await within(card).findByRole("alert")).textContent).toContain("Answer every question");
});

it("confirms before a teammate abandons a planning session", async () => {
  let taken = false;
  let abandoned = 0;
  open({
    [`${PLANNING_SESSION_PATH}/takeover`]: (init) => {
      expect(init?.method).toBe("POST");
      taken = true;
      return json(200, planningSession({ driver: { ...DRIVER, login: "bob" } }));
    },
    [`${PLANNING_SESSION_PATH}/abandon`]: (init) => {
      expect(init?.method).toBe("POST");
      abandoned += 1;
      return json(200, planningSession({ status: "abandoned" }));
    },
  });

  const card = await section();
  fireEvent.click(
    await within(card).findByRole("button", {
      name: `Take over planning session ${ID.slice(0, 8)}`,
    }),
  );
  expect(await within(card).findByText(/Driven by bob/)).toBeDefined();
  expect(taken).toBe(true);

  fireEvent.click(
    within(card).getByRole("button", { name: `Abandon planning session ${ID.slice(0, 8)}` }),
  );

  expect(await within(card).findByText(/can't be reopened/)).toBeDefined();
  expect(document.activeElement).toBe(within(card).getByRole("button", { name: "Cancel" }));
  expect(abandoned).toBe(0);

  fireEvent.click(within(card).getByRole("button", { name: "Abandon" }));

  expect(await within(card).findByText(/Abandoned/)).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Abandon planning session/ })).toBeNull();
  expect(within(card).queryByRole("button", { name: "Submit answers" })).toBeNull();
  expect(abandoned).toBe(1);
});

it("cancels an abandonment without changing the planning session", async () => {
  const calls: Call[] = open({
    [`${PLANNING_SESSION_PATH}/abandon`]: () => json(200, planningSession({ status: "abandoned" })),
  });

  const card = await section();
  fireEvent.click(
    await within(card).findByRole("button", {
      name: `Abandon planning session ${ID.slice(0, 8)}`,
    }),
  );
  fireEvent.click(within(card).getByRole("button", { name: "Cancel" }));

  expect(within(card).queryByText(/can't be reopened/)).toBeNull();
  expect(await within(card).findByText(/Driven by alice · Interviewing/)).toBeDefined();
  expect(calls.filter((call) => call.url.endsWith("/abandon"))).toHaveLength(0);
});

it("does not offer takeover to the student already driving", async () => {
  open(
    {
      [OPTIONS_PATH]: () => json(200, options()),
      [PLANNING_SESSION_PATH]: () => json(200, planningSession()),
    },
    DRIVER.id,
  );

  const card = await section();
  expect(await within(card).findByText(/Driven by alice · Interviewing/)).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Take over planning session/ })).toBeNull();
  expect(
    within(card).getByRole("button", {
      name: `Abandon planning session ${ID.slice(0, 8)}`,
    }),
  ).toBeDefined();

  fireEvent.click(
    within(card).getByRole("button", { name: `Open planning session ${ID.slice(0, 8)}` }),
  );

  expect(await within(card).findByText("Which screen?")).toBeDefined();
  expect(within(card).queryByRole("button", { name: /Take over planning session/ })).toBeNull();
  expect(
    within(card).getByRole("button", { name: `Abandon planning session ${ID.slice(0, 8)}` }),
  ).toBeDefined();
});

it("shows a clean error when takeover is refused", async () => {
  open({
    [`${PLANNING_SESSION_PATH}/takeover`]: () =>
      json(409, { detail: { code: "planning_session_abandoned" } }),
  });

  const card = await section();
  fireEvent.click(
    await within(card).findByRole("button", {
      name: `Take over planning session ${ID.slice(0, 8)}`,
    }),
  );

  expect((await within(card).findByRole("alert")).textContent).toContain("abandoned");
});
