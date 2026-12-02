// AI contribution: 50%
/**
 * The dashboard's runtime checks against the backend's generated types. These are type-level
 * assertions: `pnpm typecheck` fails when a response the dashboard reads is no longer what the
 * check accepts (a field renamed, removed, or of another type). Regenerate with `pnpm generate:api`
 * after a backend change, then fix whichever side is wrong.
 */

import type {
  Burndown,
  AnswerInput,
  AnswerRoundRequest,
  BrainstormList,
  CourseMember,
  CourseSummary,
  CurrentUser,
  EditSpecRequest,
  EstimateValues,
  JoinCode,
  JoinRequest,
  MemberAvailability,
  MilestoneStories,
  PlanningPage,
  PlanningSessionOptions,
  PlanningSessionView,
  PublishSpecRequest,
  RequirementText,
  RosterResult,
  StartPlanningSessionRequest,
  StoryEstimatesView,
  TeamAvailability,
  TeamDetail,
  TeamSummary,
  Infer,
  CreateTicketsRequest,
  EditTicketsRequest,
  TicketChoices,
  TicketAssignees,
  ApplyAssigneeRequest,
} from "@nikolai/api-client";
import { describe, expectTypeOf, it } from "vitest";

import {
  type DashboardClient,
  type FillInAction,
  type SpecAction,
  type TicketsAction,
} from "./api";
import {
  answerInputSchema,
  brainstormSchema,
  courseSchema,
  currentUserSchema,
  joinCodeSchema,
  memberAvailabilitySchema,
  memberSchema,
  milestoneStoriesSchema,
  burndownSchema,
  planningSchema,
  planningSessionOptionsSchema,
  planningSessionSchema,
  requirementTextSchema,
  rosterResultSchema,
  storyEstimatesSchema,
  teamAvailabilitySchema,
  teamDetailSchema,
  teamSchema,
  ticketAssigneesSchema,
  ticketChoicesSchema,
} from "./apiSchemas";

describe("dashboard responses match the backend's generated types", () => {
  it("GET /api/me: the server's response is what the check accepts, and back", () => {
    expectTypeOf<CurrentUser>().toExtend<Infer<typeof currentUserSchema>>();
    expectTypeOf<Infer<typeof currentUserSchema>>().toExtend<CurrentUser>();
  });

  it("GET /api/courses: the server's course is what the check accepts, and back", () => {
    expectTypeOf<CourseSummary>().toExtend<Infer<typeof courseSchema>>();
    expectTypeOf<Infer<typeof courseSchema>>().toExtend<CourseSummary>();
  });

  it("GET /api/courses/{id}/members: the member row is what the check accepts, and back", () => {
    expectTypeOf<CourseMember>().toExtend<Infer<typeof memberSchema>>();
    expectTypeOf<Infer<typeof memberSchema>>().toExtend<CourseMember>();
  });

  it("POST /api/courses/{id}/teams: the created team is what the check accepts, and back", () => {
    expectTypeOf<TeamSummary>().toExtend<Infer<typeof teamSchema>>();
    expectTypeOf<Infer<typeof teamSchema>>().toExtend<TeamSummary>();
  });

  it("POST /api/courses/join: the body the client sends is the server's JoinRequest", () => {
    expectTypeOf<Parameters<DashboardClient["joinCourse"]>[0]>().toEqualTypeOf<
      JoinRequest["join_code"]
    >();
  });

  it("POST /api/courses/{id}/join-code: the new code is what the check accepts, and back", () => {
    expectTypeOf<JoinCode>().toExtend<Infer<typeof joinCodeSchema>>();
    expectTypeOf<Infer<typeof joinCodeSchema>>().toExtend<JoinCode>();
  });

  it("GET/PUT requirement texts: the server's response is what the check accepts, and back", () => {
    expectTypeOf<RequirementText>().toExtend<Infer<typeof requirementTextSchema>>();
    expectTypeOf<Infer<typeof requirementTextSchema>>().toExtend<RequirementText>();
  });

  it("GET/POST team detail: the members and repositories shape the check accepts, and back", () => {
    expectTypeOf<TeamDetail>().toExtend<Infer<typeof teamDetailSchema>>();
    expectTypeOf<Infer<typeof teamDetailSchema>>().toExtend<TeamDetail>();
  });

  it("POST /api/courses/{id}/roster: the per-row report the check accepts, and back", () => {
    expectTypeOf<RosterResult>().toExtend<Infer<typeof rosterResultSchema>>();
    expectTypeOf<Infer<typeof rosterResultSchema>>().toExtend<RosterResult>();
  });

  it("GET /api/teams/{id}/planning: the planning page the check accepts, and back", () => {
    expectTypeOf<PlanningPage>().toExtend<Infer<typeof planningSchema>>();
    expectTypeOf<Infer<typeof planningSchema>>().toExtend<PlanningPage>();
  });

  it("GET /api/teams/{id}/availability: the team's weeks the check accepts, and back", () => {
    expectTypeOf<TeamAvailability>().toExtend<Infer<typeof teamAvailabilitySchema>>();
    expectTypeOf<Infer<typeof teamAvailabilitySchema>>().toExtend<TeamAvailability>();
  });

  it("PUT /api/teams/{id}/availability/{user}: the saved week the check accepts, and back", () => {
    expectTypeOf<MemberAvailability>().toExtend<Infer<typeof memberAvailabilitySchema>>();
    expectTypeOf<Infer<typeof memberAvailabilitySchema>>().toExtend<MemberAvailability>();
  });

  it("GET /api/teams/{id}/planning/brainstorm: the list the check accepts, and back", () => {
    expectTypeOf<BrainstormList>().toExtend<Infer<typeof brainstormSchema>>();
    expectTypeOf<Infer<typeof brainstormSchema>>().toExtend<BrainstormList>();
  });
});

describe("planning sessions match the backend's generated types", () => {
  it("GET planning session options: the repositories the check accepts, and back", () => {
    expectTypeOf<PlanningSessionOptions>().toExtend<Infer<typeof planningSessionOptionsSchema>>();
    expectTypeOf<Infer<typeof planningSessionOptionsSchema>>().toExtend<PlanningSessionOptions>();
  });

  it("GET/POST planning sessions: the view the check accepts, and back", () => {
    expectTypeOf<PlanningSessionView>().toExtend<Infer<typeof planningSessionSchema>>();
    expectTypeOf<Infer<typeof planningSessionSchema>>().toExtend<PlanningSessionView>();
  });

  it("GET ticket choices: the milestones, labels and assignees the check accepts, and back", () => {
    expectTypeOf<TicketChoices>().toExtend<Infer<typeof ticketChoicesSchema>>();
    expectTypeOf<Infer<typeof ticketChoicesSchema>>().toExtend<TicketChoices>();
  });

  it("GET/POST ticket assignees: the suggestions the check accepts, and the applied body", () => {
    expectTypeOf<TicketAssignees>().toExtend<Infer<typeof ticketAssigneesSchema>>();
    expectTypeOf<Infer<typeof ticketAssigneesSchema>>().toExtend<TicketAssignees>();
    expectTypeOf<
      Parameters<DashboardClient["assignees"]["apply"]>[3]
    >().toEqualTypeOf<ApplyAssigneeRequest>();
  });

  it("PUT tickets: the edited list the client sends is the server's edit request", () => {
    expectTypeOf<
      Extract<TicketsAction, { kind: "edit" }>["body"]
    >().toEqualTypeOf<EditTicketsRequest>();
  });

  it("POST tickets/create: the revision the client sends is the server's create request", () => {
    expectTypeOf<
      Extract<TicketsAction, { kind: "create" }>["body"]
    >().toEqualTypeOf<CreateTicketsRequest>();
  });

  it("POST planning sessions: the body the client sends is the server's start request", () => {
    expectTypeOf<
      Parameters<DashboardClient["startPlanningSession"]>[2]
    >().toEqualTypeOf<StartPlanningSessionRequest>();
  });

  it("POST a planning round's answers: the body the client sends is the server's request", () => {
    expectTypeOf<
      Parameters<DashboardClient["answerPlanningRound"]>[4]
    >().toEqualTypeOf<AnswerRoundRequest>();
    expectTypeOf<AnswerInput>().toExtend<Infer<typeof answerInputSchema>>();
  });

  it("PUT a planning session's spec: the edit the client sends is the server's request", () => {
    expectTypeOf<Extract<SpecAction, { kind: "edit" }>["body"]>().toEqualTypeOf<EditSpecRequest>();
  });

  it("POST a spec's publish: the body the client sends is the server's request", () => {
    expectTypeOf<
      Extract<SpecAction, { kind: "publish" }>["body"]
    >().toEqualTypeOf<PublishSpecRequest>();
  });

  it("GET a milestone's stories and POST fill-in: the views the checks accept, and back", () => {
    expectTypeOf<MilestoneStories>().toExtend<Infer<typeof milestoneStoriesSchema>>();
    expectTypeOf<Infer<typeof milestoneStoriesSchema>>().toExtend<MilestoneStories>();
    expectTypeOf<StoryEstimatesView>().toExtend<Infer<typeof storyEstimatesSchema>>();
    expectTypeOf<Infer<typeof storyEstimatesSchema>>().toExtend<StoryEstimatesView>();
  });

  it("GET a milestone's burndown: the view the check accepts, and back", () => {
    expectTypeOf<Burndown>().toExtend<Infer<typeof burndownSchema>>();
    expectTypeOf<Infer<typeof burndownSchema>>().toExtend<Burndown>();
  });

  it("POST fill-in/confirm: the values the client sends are the server's request", () => {
    expectTypeOf<
      Extract<FillInAction, { kind: "confirm" }>["values"]
    >().toEqualTypeOf<EstimateValues>();
  });
});
