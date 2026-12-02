// AI contribution: 50%
/**
 * Runtime checks for every API response the dashboard reads. The generated types say what the
 * server promised; these checks say what actually arrived before a view renders it. Keeping them
 * together leaves the dashboard client's own file focused on calls.
 */

import {
  array,
  boolean,
  courseRole,
  grantRole,
  literal,
  nullable,
  number,
  object,
  optional,
  string,
  type Check,
  type BrainstormList,
  type CourseMember,
  type CourseSummary,
  type CurrentUser,
  type JoinCode,
  type MemberAvailability,
  type PlanningPage,
  type PlanningSessionOptions,
  type PlanningSessionView,
  type RequirementText,
  type RosterResult,
  type TeamAccessGrant,
  type TeamAvailability,
  type TeamDetail,
  type TeamSummary,
} from "@nikolai/api-client";

export const teamSchema = object({ id: string, name: string });

export const courseSchema = object({
  id: string,
  name: string,
  role: courseRole,
  join_code: nullable(string),
  teams: array(teamSchema),
});

export const memberSchema = object({
  user_id: string,
  github_login: string,
  display_name: nullable(string),
  role: courseRole,
  team: nullable(teamSchema),
});

export const grantSchema = object({
  user_id: string,
  team_id: string,
  access_role: grantRole,
  github_login: string,
});

export const joinCodeSchema = object({ join_code: string });

export const requirementTextSchema = object({ text: string });

export const teamMemberSchema = object({
  user_id: string,
  github_login: string,
  display_name: nullable(string),
  role: literal("member", "lead"),
});

export const teamDetailSchema = object({
  id: string,
  name: string,
  course_id: string,
  members: array(teamMemberSchema),
  repositories: array(string),
});

export const planningSchema = object({
  team: object({ id: string, name: string, course: nullable(string) }),
  can_plan: boolean,
});

export const slotSchema = object({ day: number, start_minute: number });

export const memberAvailabilitySchema = object({
  user_id: string,
  github_login: string,
  display_name: nullable(string),
  availability: nullable(
    object({ time_zone: string, slots: array(slotSchema), hours_per_week: number }),
  ),
});

export const teamAvailabilitySchema = object({
  time_zone: string,
  members: array(memberAvailabilitySchema),
  best_meeting_time: nullable(object({ slot: slotSchema, cant_make_it: array(string) })),
});

export const brainstormSchema = object({
  label: string,
  repositories: array(
    object({
      full_name: string,
      status: literal("listed", "failed"),
      issues: array(object({ number: number, title: string, url: string })),
      more: boolean,
      all_url: string,
    }),
  ),
});

export const rosterRowErrorSchema = object({
  row: number,
  github_login: string,
  reason: string,
});

export const rosterResultSchema = object({
  imported: number,
  applied: number,
  errors: array(rosterRowErrorSchema),
});

export const currentUserSchema = object({
  id: string,
  github_user_id: number,
  github_login: string,
  display_name: nullable(string),
  is_instructor: boolean,
  courses: array(courseSchema),
});

export const courseCheck: Check<CourseSummary> = courseSchema;
export const currentUserCheck: Check<CurrentUser> = currentUserSchema;
export const memberCheck: Check<CourseMember> = memberSchema;
export const teamCheck: Check<TeamSummary> = teamSchema;
export const grantCheck: Check<TeamAccessGrant> = grantSchema;
export const joinCodeCheck: Check<JoinCode> = joinCodeSchema;
export const requirementTextCheck: Check<RequirementText> = requirementTextSchema;
export const teamDetailCheck: Check<TeamDetail> = teamDetailSchema;
export const rosterResultCheck: Check<RosterResult> = rosterResultSchema;
export const planningCheck: Check<PlanningPage> = planningSchema;
export const teamAvailabilityCheck: Check<TeamAvailability> = teamAvailabilitySchema;
export const memberAvailabilityCheck: Check<MemberAvailability> = memberAvailabilitySchema;
export const brainstormCheck: Check<BrainstormList> = brainstormSchema;

export const isNull: Check<null> = (value): value is null => value === null;

const planningMilestoneSchema = object({
  number: number,
  title: string,
  due_on: optional(nullable(string)),
});

const planningIssueSchema = object({
  number: number,
  title: string,
  url: string,
  planning_session_id: optional(nullable(string)),
});

const planningQuestionSchema = object({
  id: string,
  text: string,
  options: array(string),
  recommended: number,
  other_index: number,
});

const planningAnswerSchema = object({
  question_id: string,
  answered_by: string,
  choice: optional(nullable(number)),
  free_text: optional(nullable(string)),
});

const planningRoundSchema = object({
  number: number,
  status: literal("running", "completed", "failed", "interrupted"),
  failure_code: optional(nullable(string)),
  failure_reason: optional(nullable(string)),
  questions: array(planningQuestionSchema),
  answers: array(planningAnswerSchema),
});

const planningStatusSchema = literal(
  "interviewing",
  "writing_spec",
  "spec_draft",
  "spec_published",
  "tickets_draft",
  "tickets_created",
  "abandoned",
);

const planningDriverSchema = object({ id: string, login: string });

export const planningSessionSchema = object({
  planning_session_id: string,
  status: planningStatusSchema,
  driver: planningDriverSchema,
  milestone: planningMilestoneSchema,
  issues: array(planningIssueSchema),
  round: planningRoundSchema,
  rounds: array(planningRoundSchema),
});

const planningSessionSummarySchema = object({
  planning_session_id: string,
  repository: string,
  status: planningStatusSchema,
  driver: planningDriverSchema,
  milestone: planningMilestoneSchema,
  updated_at: string,
});

export const planningSessionOptionsSchema = object({
  has_project_requirements: boolean,
  planning_sessions: array(planningSessionSummarySchema),
  repositories: array(
    object({
      full_name: string,
      status: literal("listed", "failed"),
      milestones: array(planningMilestoneSchema),
      brainstorm_issues: array(planningIssueSchema),
      more: boolean,
      all_url: string,
    }),
  ),
});

export const answerInputSchema = object({
  question_id: string,
  choice: optional(nullable(number)),
  free_text: optional(nullable(string)),
});

export const planningSessionCheck: Check<PlanningSessionView> = planningSessionSchema;
export const planningSessionOptionsCheck: Check<PlanningSessionOptions> =
  planningSessionOptionsSchema;
