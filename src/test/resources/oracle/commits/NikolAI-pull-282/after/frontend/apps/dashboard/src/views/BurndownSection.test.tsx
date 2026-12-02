// AI contribution: 50%
/**
 * The planning page's Burndown card (#254): a milestone's chart against the ideal line, its scope
 * jumps, the stories without points and its empty state, with only `fetch` mocked. Staff read the
 * same chart.
 */

import { fireEvent, render, screen, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const REPO = "Pixel-Org/App";
const BURNDOWN_PATH = `repos/${REPO}/planning/milestones/3/burndown`;

const OPTIONS = {
  has_project_requirements: true,
  planning_sessions: [],
  repositories: [
    {
      full_name: REPO,
      status: "listed",
      milestones: [{ number: 3, title: "Iteration 3", due_on: "2026-12-01T07:00:00Z" }],
      brainstorm_issues: [],
      more: false,
      all_url: `https://github.com/${REPO}/issues`,
    },
  ],
};

function day(date: string, open: number, total: number, added = 0, stories: number[] = []) {
  return {
    date,
    open_points: open,
    total_points: total,
    added_points: added,
    added_stories: stories,
  };
}

const BURNDOWN = {
  milestone_number: 3,
  milestone_title: "Iteration 3",
  days: [day("2026-11-20", 8, 8), day("2026-11-21", 5, 10, 2, [6])],
  ideal: { start: "2026-11-03", due: "2026-12-01", points: 8 },
  unpointed: [
    { number: 7, title: "US-7: Sort", url: `https://github.com/${REPO}/issues/7`, state: "open" },
    {
      number: 8,
      title: "US-8: Badge",
      url: `https://github.com/${REPO}/issues/8`,
      state: "closed",
    },
  ],
};
const EMPTY = { milestone_number: 3, milestone_title: null, days: [], ideal: null, unpointed: [] };

/** Opens the planning page with the burndown answered by `burndown`, and picks milestone 3. */
async function openBurndown(burndown: Response, canPlan = true): Promise<HTMLElement> {
  const routes: Record<string, () => Response> = {
    [`teams/${TEAM.id}/planning`]: () => json(200, { ...PLANNING, can_plan: canPlan }),
    [`teams/${TEAM.id}/planning/sessions/options`]: () => json(200, OPTIONS),
    [BURNDOWN_PATH]: () => burndown.clone(),
  };
  const fetchImpl: FetchLike = (url) => {
    const route = routes[url.slice("https://api.test/api/".length)];
    return Promise.resolve(route?.() ?? json(404, { detail: "Not Found" }));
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
  const heading = await screen.findByRole("heading", { name: "Burndown" });
  const card = heading.closest("section");
  if (!(card instanceof HTMLElement)) throw new Error("The heading has no card");
  const select = await within(card).findByRole("combobox", { name: "Milestone of the burndown" });
  fireEvent.change(select, { target: { value: `${REPO}#3` } });
  return card;
}

it("charts a milestone's open points against the ideal line, with its scope jump", async () => {
  const card = await openBurndown(json(200, BURNDOWN));

  expect(await within(card).findByRole("img", { name: "Burndown of Iteration 3" })).toBeDefined();
  expect(within(card).getByText("5 of 10 story points still open on 2026-11-21.")).toBeDefined();
  expect(within(card).getByText("Ideal, 2026-11-03 to 2026-12-01")).toBeDefined();
  const rows = within(card).getAllByRole("row").slice(1);
  expect(rows.map((row) => row.textContent)).toEqual(["2026-11-2088", "2026-11-21510"]);
  expect(within(card).getByText("2026-11-21: +2 points, stories #6")).toBeDefined();
});

it("counts and lists the stories without points", async () => {
  const card = await openBurndown(json(200, BURNDOWN));

  expect(
    await within(card).findByRole("heading", { name: "Stories without points (2)" }),
  ).toBeDefined();
  const sort = within(card).getByRole("link", { name: "#7 US-7: Sort" });
  expect(sort.getAttribute("href")).toBe(`https://github.com/${REPO}/issues/7`);
  expect(
    within(card).getByRole("link", { name: "#8 US-8: Badge" }).parentElement?.textContent,
  ).toBe("#8 US-8: Badge (closed)");
});

it("says there is no burndown yet before the first daily snapshot", async () => {
  const card = await openBurndown(json(200, EMPTY));

  expect(await within(card).findByText(/No burndown yet/)).toBeDefined();
  expect(within(card).queryByRole("img")).toBeNull();
});

it("says a milestone with no due date has no ideal line", async () => {
  const card = await openBurndown(json(200, { ...BURNDOWN, ideal: null, unpointed: [] }));

  expect(await within(card).findByText(/no due date, so there is no ideal line/)).toBeDefined();
  expect(within(card).queryByText(/^Ideal,/)).toBeNull();
  expect(within(card).queryByRole("heading", { name: /Stories without points/ })).toBeNull();
});

it("shows staff the same chart, read-only", async () => {
  const card = await openBurndown(json(200, BURNDOWN), false);

  expect(await within(card).findByRole("img", { name: "Burndown of Iteration 3" })).toBeDefined();
  expect(within(card).queryAllByRole("button")).toEqual([]);
});

it("says when the burndown can't be read", async () => {
  const card = await openBurndown(json(403, { detail: "Forbidden" }));

  expect((await within(card).findByRole("alert")).textContent).toBe(
    "You don't have access to this team's burndown.",
  );
});

it("leaves a gap where a day has no snapshot, and names the day", async () => {
  const gap = [day("2026-11-20", 8, 8), day("2026-11-21", 6, 8), day("2026-11-23", 3, 8)];
  const card = await openBurndown(json(200, { ...BURNDOWN, days: gap }));

  expect(await within(card).findByText("No snapshot on 2026-11-22.")).toBeDefined();
  // 20 to 21 November is a line; 23 November, alone after the gap, is a point.
  expect(card.querySelectorAll("polyline.open")).toHaveLength(1);
  expect(card.querySelectorAll("polyline.total")).toHaveLength(1);
  expect(card.querySelectorAll("circle.open")).toHaveLength(1);
});

it("says a story added without points was added, not that it added +0 points", async () => {
  const days = [day("2026-11-20", 8, 8), day("2026-11-21", 8, 8, 0, [7])];
  const card = await openBurndown(json(200, { ...BURNDOWN, days }));

  expect(
    await within(card).findByText("2026-11-21: stories #7 added, without points yet"),
  ).toBeDefined();
  expect(within(card).queryByText(/\+0 points/)).toBeNull();
});

it("marks a day with gaps on both sides with a point, and names several missing days", async () => {
  const gaps = [day("2026-11-20", 8, 8), day("2026-11-23", 5, 8), day("2026-11-25", 3, 8)];
  const card = await openBurndown(json(200, { ...BURNDOWN, days: gaps }));

  expect(
    await within(card).findByText("No snapshot on 2026-11-21, 2026-11-22, 2026-11-24."),
  ).toBeDefined();
  expect(card.querySelectorAll("circle.open")).toHaveLength(3);
});
