// AI contribution: 50%
/**
 * The availability grid on the planning page (US-19.2, #242): a student marks and saves their own
 * week, reads teammates' weeks without changing them, and staff read everything. The team's best
 * meeting time (US-19.3, #243) shows above the grid. Only `fetch` is mocked; the page is shown in
 * a fixed time zone.
 */

import { fireEvent, render, screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { DashboardClient, type FetchLike } from "../lib/api";
import { PLANNING, TEAM, json, type Call } from "../test/fixtures";
import { PlanningPage } from "./PlanningPage";

const ZONE = "America/Toronto";
const ALICE_ID = "44444444-4444-4444-4444-444444444444";
const CAROL_ID = "88888888-8888-8888-8888-888888888888";
const AVAILABILITY_PATH = `teams/${TEAM.id}/availability?time_zone=America%2FToronto`;
const SAVE_PATH = `teams/${TEAM.id}/availability/${ALICE_ID}`;
const MONDAY_9AM = { day: 0, start_minute: 540 };

const alice = (availability: unknown) => ({
  user_id: ALICE_ID,
  github_login: "alice",
  display_name: "Alice",
  availability,
});
const CAROL_EMPTY = {
  user_id: CAROL_ID,
  github_login: "carol",
  display_name: null,
  availability: null,
};
const CAROL_TUESDAY = {
  ...CAROL_EMPTY,
  availability: {
    time_zone: "Europe/Paris",
    slots: [{ day: 1, start_minute: 600 }],
    hours_per_week: 0.5,
  },
};
const team = (...members: unknown[]) =>
  json(200, { time_zone: ZONE, members, best_meeting_time: null });
const teamMeeting = (best: unknown, ...members: unknown[]) =>
  json(200, { time_zone: ZONE, members, best_meeting_time: best });
const ALICE_MONDAY = alice({ time_zone: ZONE, slots: [MONDAY_9AM], hours_per_week: 0.5 });
// The page's other sections load too; empty lists keep their alerts out of these tests.
const EMPTY_SECTIONS = {
  [`teams/${TEAM.id}/planning/brainstorm`]: json(200, { label: "brainstorm", repositories: [] }),
  [`teams/${TEAM.id}/planning/sessions/options`]: json(200, {
    has_project_requirements: true,
    planning_sessions: [],
    repositories: [],
  }),
};

/** Answers each request by method and path after `/api/`. */
function show(routes: Record<string, Response>, viewerId = ALICE_ID): Call[] {
  const calls: Call[] = [];
  const fetchImpl: FetchLike = (url, init) => {
    calls.push({ url, init });
    const path = url.slice("https://api.test/api/".length);
    const key = init?.method === "PUT" ? `PUT ${path}` : path;
    const answer = routes[key] ?? EMPTY_SECTIONS[key];
    return Promise.resolve(answer?.clone() ?? json(404, { detail: "Not found" }));
  };
  render(
    <PlanningPage
      client={new DashboardClient("https://api.test", fetchImpl)}
      teamId={TEAM.id}
      viewerId={viewerId}
      timeZone={ZONE}
      back={null}
      onSignedOut={() => undefined}
    />,
  );
  return calls;
}

// The grid has a button per half hour of the week. Finding one by role and name makes Testing
// Library work out every button's accessible name, which took over 5 s on the CI runners (#273),
// so slots are found by their aria-label and the save button by its text. Checks that a button is
// absent keep the role query, because the student's own grid stays mounted, hidden, behind a
// teammate's week.
const BUTTON = { selector: "button" };

const planning = (canPlan: boolean) => json(200, { ...PLANNING, can_plan: canPlan });

describe("the availability section", () => {
  it("lets a student mark slots in their own time zone and save them", async () => {
    const saved = alice({
      time_zone: ZONE,
      slots: [MONDAY_9AM, { day: 0, start_minute: 570 }],
      hours_per_week: 1,
    });
    const routes = {
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_EMPTY),
      [`PUT ${SAVE_PATH}`]: json(200, saved),
    };
    const calls = show(routes);

    fireEvent.click(await screen.findByLabelText("Monday 09:00", BUTTON));
    routes[AVAILABILITY_PATH] = team(saved, CAROL_EMPTY); // The team read again after the save.
    fireEvent.click(screen.getByLabelText("Monday 09:30", BUTTON));
    fireEvent.click(screen.getByText("Save availability", BUTTON));

    expect(await screen.findByText("Saved.")).toBeDefined();
    const put = calls.find((call) => call.init?.method === "PUT");
    expect(put?.url).toBe(`https://api.test/api/${SAVE_PATH}`);
    const body = put?.init?.body;
    expect(JSON.parse(typeof body === "string" ? body : "")).toEqual({
      time_zone: ZONE,
      slots: [MONDAY_9AM, { day: 0, start_minute: 570 }],
    });
    expect(screen.getByLabelText("Monday 09:00", BUTTON).getAttribute("aria-pressed")).toBe("true");
    expect(screen.getByText(/1 h a week/)).toBeDefined();
  });

  it("says which time zone the student's saved week is stored in", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(
        alice({ time_zone: "Europe/Paris", slots: [MONDAY_9AM], hours_per_week: 0.5 }),
      ),
    });

    expect(await screen.findByText("Your week is saved in Europe/Paris.")).toBeDefined();
  });

  it("names no saved time zone before the student saves a week", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null)),
    });

    await screen.findByText("Save availability", BUTTON);
    expect(screen.queryByText(/Your week is saved in/)).toBeNull();
  });

  it("says what the slots are for and which time zone the grid shows", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null)),
    });

    expect(
      await screen.findByText(/time you set aside each week to work on the project/),
    ).toBeDefined();
    expect(screen.getByText(/Suggested assignees follow these slots/)).toBeDefined();
    expect(screen.getByText(/Times are in America\/Toronto/)).toBeDefined();
  });

  it("shows a teammate's week read-only, and marks one who entered nothing", async () => {
    const calls = show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_TUESDAY, {
        ...CAROL_EMPTY,
        github_login: "dan",
        user_id: "d",
      }),
    });
    const members = await screen.findByRole("list", { name: "Team members" });
    expect(within(members).getByText(/dan · not entered yet/)).toBeDefined();

    fireEvent.click(within(members).getByRole("button", { name: /carol/ }));

    const grid = screen.getByRole("table", { name: "carol's week" });
    expect(within(grid).queryAllByRole("button")).toHaveLength(0);
    expect(within(grid).getByLabelText("Tuesday 10:00, available")).toBeDefined();
    expect(screen.queryByRole("button", { name: "Save availability" })).toBeNull();

    fireEvent.click(within(members).getByRole("button", { name: /dan/ }));

    expect(screen.getByText("dan hasn't entered their availability yet.")).toBeDefined();
    expect(calls.some((call) => call.init?.method === "PUT")).toBe(false);
  });

  it("keeps unsaved marks while the student looks at a teammate's week", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_TUESDAY),
    });
    fireEvent.click(await screen.findByLabelText("Monday 09:00", BUTTON));
    const members = screen.getByRole("list", { name: "Team members" });

    fireEvent.click(within(members).getByRole("button", { name: /carol/ }));
    fireEvent.click(within(members).getByRole("button", { name: /alice/ }));

    expect(screen.getByLabelText("Monday 09:00", BUTTON).getAttribute("aria-pressed")).toBe("true");
  });

  it("is read-only for staff, who see every member's week", async () => {
    show(
      {
        [`teams/${TEAM.id}/planning`]: planning(false),
        [AVAILABILITY_PATH]: team(CAROL_TUESDAY),
      },
      "staff",
    );

    expect(await screen.findByRole("table", { name: "carol's week" })).toBeDefined();
    expect(screen.queryByRole("button", { name: "Save availability" })).toBeNull();
    expect(screen.queryByRole("button", { name: /^Monday/ })).toBeNull();
  });

  it("says so cleanly when the save is refused, and keeps the marked slots", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null)),
      [`PUT ${SAVE_PATH}`]: json(403, { detail: "Only the team's students plan" }),
    });

    fireEvent.click(await screen.findByLabelText("Monday 09:00", BUTTON));
    fireEvent.click(screen.getByText("Save availability", BUTTON));

    // The other cards' requests go unanswered here and show alerts of their own.
    const card = screen.getByRole("heading", { name: "Availability" }).closest("section");
    if (!(card instanceof HTMLElement)) throw new Error("The heading has no card");
    expect((await within(card).findByRole("alert")).textContent).toBe(
      "Only the team's students can change their availability.",
    );
    expect(screen.getByLabelText("Monday 09:00", BUTTON).getAttribute("aria-pressed")).toBe("true");
  });

  it("says when nobody on the team has entered anything yet", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_EMPTY),
    });

    expect(
      await screen.findByText("Nobody on the team has entered their availability yet."),
    ).toBeDefined();
  });
});

describe("the best meeting time", () => {
  const bestTime = () => screen.findByRole("region", { name: "Best meeting time" });

  it("shows the slot most students share and who can't make it", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: teamMeeting(
        { slot: MONDAY_9AM, cant_make_it: [CAROL_ID] },
        ALICE_MONDAY,
        CAROL_EMPTY,
      ),
    });

    const best = await bestTime();
    expect(within(best).getByText("Monday 09:00")).toBeDefined();
    expect(within(best).getByText("Can't make it: carol (not entered yet)")).toBeDefined();
  });

  it("says when everyone can make it", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(false),
      [AVAILABILITY_PATH]: teamMeeting({ slot: MONDAY_9AM, cant_make_it: [] }, ALICE_MONDAY),
    });

    expect(within(await bestTime()).getByText("Everyone can make it.")).toBeDefined();
  });

  it("says nobody has entered availability instead of suggesting a time", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_EMPTY),
    });

    const best = await bestTime();
    expect(
      within(best).getByText("Nobody on the team has entered their availability yet."),
    ).toBeDefined();
    expect(within(best).queryByText(/Can't make it/)).toBeNull();
  });

  it("says no time can be suggested when the weeks entered are empty", async () => {
    show({
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice({ time_zone: ZONE, slots: [], hours_per_week: 0 })),
    });

    expect(within(await bestTime()).getByText(/Nobody has marked a slot yet/)).toBeDefined();
  });

  it("follows a student's saved week", async () => {
    const routes = {
      [`teams/${TEAM.id}/planning`]: planning(true),
      [AVAILABILITY_PATH]: team(alice(null), CAROL_EMPTY),
      [`PUT ${SAVE_PATH}`]: json(200, ALICE_MONDAY),
    };
    show(routes);
    fireEvent.click(await screen.findByLabelText("Monday 09:00", BUTTON));
    routes[AVAILABILITY_PATH] = teamMeeting(
      { slot: MONDAY_9AM, cant_make_it: [CAROL_ID] },
      ALICE_MONDAY,
      CAROL_EMPTY,
    );

    fireEvent.click(screen.getByText("Save availability", BUTTON));

    expect(await within(await bestTime()).findByText("Monday 09:00")).toBeDefined();
  });
});
