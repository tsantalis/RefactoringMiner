// AI contribution: 50%
/**
 * Everything the NikolAI front ends share: the backend's response types, generated from its
 * OpenAPI schema (`src/schema.d.ts`, `pnpm generate:api`), the runtime checks that accept those
 * responses, the HTTP client, and the course roles. Import these names rather than
 * `components["schemas"][...]`, so a renamed backend model breaks here, in one place.
 */

import type { components } from "./schema";

export * from "./checks";
export * from "./http";
export * from "./roles";

type Schemas = components["schemas"];

/** `GET /api/me`: the signed-in user, with every course they belong to. */
export type CurrentUser = Schemas["Me"];
export type CourseSummary = Schemas["CourseSummary"];
/** `GET /api/courses/{course_id}/grants`: one active team access grant in the course. */
export type TeamAccessGrant = Schemas["TeamAccessGrant"];

/** `GET /api/courses/{course_id}/members`: one active member of the course. */
export type CourseMember = Schemas["CourseMember"];
/** `POST /api/courses/{course_id}/teams`: the team that was created. */
export type TeamSummary = Schemas["TeamSummary"];
/** `POST /api/courses/{course_id}/join-code`: the course's new join code. */
export type JoinCode = Schemas["JoinCode"];
/** `POST /api/courses/join`: the code a student redeems; the response is the joined course. */
export type JoinRequest = Schemas["JoinRequest"];
/** `GET /api/courses/{course_id}/teams/{team_id}`: a team with its members and repositories. */
export type TeamDetail = Schemas["TeamDetail"];
/** `POST /api/courses/{course_id}/roster`: how many rows were saved, and why the rest weren't. */
export type RosterResult = Schemas["RosterResult"];
/** `GET`/`PUT /api/courses/{course_id}/course-requirements` and `.../project-requirements`. */
export type RequirementText = Schemas["RequirementText"];

/** `GET /api/teams/{team_id}/planning`: the team, and whether the viewer may plan for it. */
export type PlanningPage = Schemas["PlanningPage"];
/** `GET /api/teams/{team_id}/availability`: every student's weekly slots, in the viewer's zone. */
export type TeamAvailability = Schemas["TeamAvailability"];
/** One student on the team; `availability` is null until they enter any. */
export type MemberAvailability = Schemas["MemberAvailability"];
/** One 30-minute slot: `day` 0 is Monday, `start_minute` is minutes after midnight. */
export type AvailabilitySlot = Schemas["Slot"];
/** `PUT /api/teams/{team_id}/availability/{user_id}`: the caller's whole week. */
export type AvailabilityUpdate = Schemas["AvailabilityUpdate"];
/** `GET /api/teams/{team_id}/planning/brainstorm`: each repository's open brainstorm issues. */
export type BrainstormList = Schemas["BrainstormList"];
export type RepositoryBrainstorm = Schemas["RepositoryBrainstorm"];

/** `GET /api/teams/{team_id}/planning/sessions/options`: what a team can plan from. */
export type PlanningSessionOptions = Schemas["PlanningSessionOptions"];
export type PlanningSessionRepositoryOptions = Schemas["PlanningSessionRepositoryOptions"];
export type PlanningMilestone = Schemas["PlanningMilestone"];
export type PlanningIssue = Schemas["PlanningIssue"];
/** `GET`/`POST /api/repos/{owner}/{repo}/planning/sessions...`: the planning session and its newest round. */
export type PlanningSessionView = Schemas["PlanningSessionView"];
export type PlanningSessionSummary = Schemas["PlanningSessionSummary"];
export type PlanningSessionStatus = PlanningSessionView["status"];
export type PlanningDriver = Schemas["PlanningDriver"];
export type PlanningRoundView = Schemas["PlanningRoundView"];
export type PlanningQuestionView = Schemas["PlanningQuestionView"];
export type PlanningAnswerView = Schemas["PlanningAnswerView"];
export type StartPlanningSessionRequest = Schemas["StartPlanningSessionRequest"];
export type AnswerRoundRequest = Schemas["AnswerRoundRequest"];
export type AnswerInput = Schemas["AnswerInput"];
export type PlanningSpecView = Schemas["PlanningSpecView"];
export type EditSpecRequest = Schemas["EditSpecRequest"];
export type PublishSpecRequest = Schemas["PublishSpecRequest"];
export type PlanningTicketsView = Schemas["PlanningTicketsView"];
export type TicketStory = Schemas["TicketStory"];
export type TicketTask = Schemas["TicketTask"];
export type EditTicketsRequest = Schemas["EditTicketsRequest"];
export type TicketChoices = Schemas["TicketChoices"];
export type CreateTicketsRequest = Schemas["CreateTicketsRequest"];
export type TicketIssueView = Schemas["TicketIssueView"];
/** `GET /api/repos/{owner}/{repo}/planning/milestones/{n}/stories`: a milestone's user stories. */
export type MilestoneStories = Schemas["MilestoneStories"];
/** One story, and the answer to `POST .../planning/stories/{n}/fill-in` and `.../confirm`. */
export type StoryEstimatesView = Schemas["StoryEstimatesView"];
export type StoryEstimates = Schemas["StoryEstimates"];
export type EmptyFields = Schemas["EmptyFields"];
export type FillInView = Schemas["FillInView"];
/** Where a confirm's values went on the Projects boards, and the values left to copy (#253). */
export type BoardEstimates = Schemas["BoardEstimates"];
/** The values a suggestion holds, and the body of `POST .../fill-in/confirm`. */
export type EstimateValues = Schemas["EstimateValues"];
export type TicketAssignees = Schemas["TicketAssignees"];
export type StoryAssignees = Schemas["StoryAssignees"];
export type ApplyAssigneeRequest = Schemas["ApplyAssigneeRequest"];
/** `GET /api/repos/{owner}/{repo}/planning/milestones/{n}/burndown`: a milestone's burndown. */
export type Burndown = Schemas["Burndown"];
export type BurndownDay = Schemas["BurndownDay"];
export type IdealLine = Schemas["IdealLine"];
export type UnpointedStory = Schemas["UnpointedStory"];

/** `GET /api/repos/{owner}/{repo}/pulls/{number}`: the PR, its review runs and findings. */
export type PullRequestFeedback = Schemas["PullRequestFeedback"];
export type ReviewRun = Schemas["ReviewRun"];
export type Finding = Schemas["Finding"];
export type RunStatus = ReviewRun["status"];
export type Severity = NonNullable<Finding["severity"]>;

/** `GET /api/repos/{owner}/{repo}/pulls/{number}/refactorings`. */
export type PullRequestRefactorings = Schemas["PullRequestRefactorings"];
/** `GET /api/repos/{owner}/{repo}/pulls/{number}/insights`. */
export type PullInsights = Schemas["PullInsights"];
/** `GET`/`POST /api/repos/{owner}/{repo}/pulls/{number}/review-ratings`. */
export type PullReviewRatings = Schemas["PullReviewRatings"];
/** `GET /api/repos/{owner}/{repo}/team`. */
export type TeamOverview = Schemas["TeamOverview"];
export type BacklogCoverage = Schemas["BacklogCoverage"];
/** `GET /api/repos/{owner}/{repo}/issues/{number}/story-review`. */
export type StoryReview = Schemas["StoryReview"];
/** `.../story-review/status`, and the answer to `POST .../story-review`. */
export type StoryReviewState = Schemas["StoryReviewState"];
/** `POST /api/findings/{finding_id}/actions`: the request body. */
export type FindingActionRequest = Schemas["FindingActionRequest"];
