// AI contribution: 50%
/** Calls the NikolAI API from the dashboard. Only `fetch` is replaceable, so tests mock it. */

import {
  array,
  encodePath,
  joinBase,
  requestJson,
  type AnswerRoundRequest,
  type ApiResult,
  type AvailabilityUpdate,
  type BrainstormList,
  type CourseMember,
  type CourseRole,
  type CourseSummary,
  type CurrentUser,
  type EditSpecRequest,
  type CreateTicketsRequest,
  type EditTicketsRequest,
  type PublishSpecRequest,
  type FetchLike,
  type JoinCode,
  type MemberAvailability,
  type PlanningPage,
  type PlanningSessionOptions,
  type PlanningSessionView,
  type RequirementText,
  type StartPlanningSessionRequest,
  type RosterResult,
  type TeamAvailability,
  type TeamDetail,
  type TeamAccessGrant,
  type TeamSummary,
  type TicketChoices,
} from "@nikolai/api-client";

import {
  brainstormCheck,
  courseCheck,
  currentUserCheck,
  grantCheck,
  isNull,
  joinCodeCheck,
  memberAvailabilityCheck,
  memberCheck,
  planningCheck,
  planningSessionCheck,
  planningSessionOptionsCheck,
  requirementTextCheck,
  rosterResultCheck,
  teamAvailabilityCheck,
  teamCheck,
  teamDetailCheck,
  ticketChoicesCheck,
} from "./apiSchemas";
import { TicketAssigneesClient } from "./ticketAssigneesApi";

export { REQUEST_FAILED, UNREADABLE, UNREACHABLE } from "@nikolai/api-client";
// The form input limits live in their own module; views keep importing them from here.
export * from "./inputLimits";
export type { ApiResult, FetchLike };

/** The two requirement texts a course stores, and the `${kind}-requirements` suffix they share. */
export type RequirementKind = "course" | "project";

/** What a student does with a planning session's spec. */
export type SpecAction =
  | { kind: "write" }
  | { kind: "edit"; body: EditSpecRequest }
  | { kind: "publish"; body: PublishSpecRequest };

/** What a student does with a planning session's proposed tickets. */
export type TicketsAction =
  | { kind: "propose" }
  | { kind: "edit"; body: EditTicketsRequest }
  | { kind: "create"; body: CreateTicketsRequest };

/** A write to the spec or to the tickets, each with only its own actions. */
export type PlanningWrite =
  { resource: "spec"; action: SpecAction } | { resource: "tickets"; action: TicketsAction };

export class DashboardClient {
  private readonly baseUrl: string;
  /** Suggested assignees of a planning session's tickets (#251). */
  readonly assignees: TicketAssigneesClient;

  constructor(
    baseUrl: string,
    private readonly fetchImpl: FetchLike = (input, init) => fetch(input, init),
  ) {
    this.baseUrl = joinBase(baseUrl);
    this.assignees = new TicketAssigneesClient((...parts) => this.repoPath(...parts), fetchImpl);
  }

  private coursePath(courseId: string, ...rest: string[]): string {
    return [`${this.baseUrl}/api/courses`, courseId, ...rest]
      .map((part, index) => (index === 0 ? part : encodePath(part)))
      .join("/");
  }

  private repoPath(owner: string, repo: string, ...rest: string[]): string {
    return `${this.baseUrl}/api/repos/${encodePath(owner, repo, ...rest)}`;
  }

  getCurrentUser(signal?: AbortSignal): Promise<ApiResult<CurrentUser>> {
    return requestJson(this.fetchImpl, `${this.baseUrl}/api/me`, currentUserCheck, { signal });
  }

  getCourse(courseId: string, signal?: AbortSignal): Promise<ApiResult<CourseSummary>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId), courseCheck, { signal });
  }

  createCourse(name: string): Promise<ApiResult<CourseSummary>> {
    return requestJson(this.fetchImpl, `${this.baseUrl}/api/courses`, courseCheck, {
      method: "POST",
      body: { name },
    });
  }

  /** Sends the code unchanged: the server normalises it (`normalize_join_code`) and 404s a bad one. */
  joinCourse(joinCode: string): Promise<ApiResult<CourseSummary>> {
    return requestJson(this.fetchImpl, `${this.baseUrl}/api/courses/join`, courseCheck, {
      method: "POST",
      body: { join_code: joinCode },
    });
  }

  rotateJoinCode(courseId: string): Promise<ApiResult<JoinCode>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId, "join-code"), joinCodeCheck, {
      method: "POST",
    });
  }

  createTeam(courseId: string, name: string): Promise<ApiResult<TeamSummary>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId, "teams"), teamCheck, {
      method: "POST",
      body: { name },
    });
  }

  listMembers(courseId: string, signal?: AbortSignal): Promise<ApiResult<CourseMember[]>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId, "members"), array(memberCheck), {
      signal,
    });
  }

  promoteToTa(courseId: string, userId: string): Promise<ApiResult<CourseMember>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "members", userId, "promote"),
      memberCheck,
      { method: "POST" },
    );
  }

  getTeam(courseId: string, teamId: string, signal?: AbortSignal): Promise<ApiResult<TeamDetail>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "teams", teamId),
      teamDetailCheck,
      { signal },
    );
  }

  /** `GET /api/teams/{team_id}/planning`: the team, and whether the viewer may plan for it. */
  getPlanning(teamId: string, signal?: AbortSignal): Promise<ApiResult<PlanningPage>> {
    return requestJson(
      this.fetchImpl,
      `${this.baseUrl}/api/teams/${encodePath(teamId)}/planning`,
      planningCheck,
      { signal },
    );
  }

  getBrainstorm(teamId: string, signal?: AbortSignal): Promise<ApiResult<BrainstormList>> {
    return requestJson(
      this.fetchImpl,
      `${this.baseUrl}/api/teams/${encodePath(teamId)}/planning/brainstorm`,
      brainstormCheck,
      { signal },
    );
  }

  getPlanningSessionOptions(
    teamId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionOptions>> {
    return requestJson(
      this.fetchImpl,
      `${this.baseUrl}/api/teams/${encodePath(teamId)}/planning/sessions/options`,
      planningSessionOptionsCheck,
      { signal },
    );
  }

  /** `GET /api/teams/{team_id}/availability`: every student's week, shown in `timeZone`. */
  getAvailability(
    teamId: string,
    timeZone: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<TeamAvailability>> {
    const zone = encodeURIComponent(timeZone);
    return requestJson(
      this.fetchImpl,
      `${this.baseUrl}/api/teams/${encodePath(teamId)}/availability?time_zone=${zone}`,
      teamAvailabilityCheck,
      { signal },
    );
  }

  startPlanningSession(
    owner: string,
    repo: string,
    body: StartPlanningSessionRequest,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions"),
      planningSessionCheck,
      { method: "POST", body, signal },
    );
  }

  getPlanningSession(
    owner: string,
    repo: string,
    planningSessionId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions", planningSessionId),
      planningSessionCheck,
      { signal },
    );
  }

  answerPlanningRound(
    owner: string,
    repo: string,
    planningSessionId: string,
    number: number,
    body: AnswerRoundRequest,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(
        owner,
        repo,
        "planning",
        "sessions",
        planningSessionId,
        "rounds",
        String(number),
        "answers",
      ),
      planningSessionCheck,
      { method: "POST", body, signal },
    );
  }

  retryPlanningRound(
    owner: string,
    repo: string,
    planningSessionId: string,
    number: number,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(
        owner,
        repo,
        "planning",
        "sessions",
        planningSessionId,
        "rounds",
        String(number),
        "retry",
      ),
      planningSessionCheck,
      { method: "POST", signal },
    );
  }

  /** `POST .../rounds/next`: write another round grounded in every earlier answer. */
  nextPlanningRound(
    owner: string,
    repo: string,
    planningSessionId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions", planningSessionId, "rounds", "next"),
      planningSessionCheck,
      { method: "POST", signal },
    );
  }

  /** `POST .../takeover`: another teammate becomes the driver; answers keep their author. */
  takeOverPlanningSession(
    owner: string,
    repo: string,
    planningSessionId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions", planningSessionId, "takeover"),
      planningSessionCheck,
      { method: "POST", signal },
    );
  }

  /** `POST .../abandon`: end the planning session and release its brainstorm issue claims. */
  abandonPlanningSession(
    owner: string,
    repo: string,
    planningSessionId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<PlanningSessionView>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions", planningSessionId, "abandon"),
      planningSessionCheck,
      { method: "POST", signal },
    );
  }

  /**
   * Write a planning session's spec or tickets. Spec: `write` drafts it (`POST .../spec`),
   * `edit` saves the student's changes (`PUT`) and `publish` creates the epic on GitHub
   * (`POST .../spec/publish`). Tickets: `propose` (or retry) is `POST .../tickets`, `edit` is
   * `PUT` and `create` puts them on GitHub, or the ones a failed attempt missed
   * (`POST .../tickets/create`).
   */
  planningWrite(
    [owner, repo, planningSessionId]: [string, string, string],
    { resource, action }: PlanningWrite,
  ): Promise<ApiResult<PlanningSessionView>> {
    const path = ["planning", "sessions", planningSessionId, resource];
    if (action.kind === "publish" || action.kind === "create") path.push(action.kind);
    return requestJson(this.fetchImpl, this.repoPath(owner, repo, ...path), planningSessionCheck, {
      method: action.kind === "edit" ? "PUT" : "POST",
      ...("body" in action ? { body: action.body } : {}),
    });
  }

  /** `GET .../tickets/choices`: the repository's open milestones and feature labels, and the
   *  team's students a story can be assigned to. */
  getTicketChoices(
    owner: string,
    repo: string,
    planningSessionId: string,
    signal?: AbortSignal,
  ): Promise<ApiResult<TicketChoices>> {
    return requestJson(
      this.fetchImpl,
      this.repoPath(owner, repo, "planning", "sessions", planningSessionId, "tickets", "choices"),
      ticketChoicesCheck,
      { signal },
    );
  }

  /** `PUT /api/teams/{team_id}/availability/{user_id}`: replace the caller's own week. */
  saveAvailability(
    teamId: string,
    userId: string,
    week: AvailabilityUpdate,
  ): Promise<ApiResult<MemberAvailability>> {
    return requestJson(
      this.fetchImpl,
      `${this.baseUrl}/api/teams/${encodePath(teamId)}/availability/${encodePath(userId)}`,
      memberAvailabilityCheck,
      { method: "PUT", body: week },
    );
  }

  /** Rows go as the instructor pasted them: the server report is what the page shows. */
  importRoster(courseId: string, entries: RosterEntry[]): Promise<ApiResult<RosterResult>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId, "roster"), rosterResultCheck, {
      method: "POST",
      body: { entries },
    });
  }

  linkRepository(
    courseId: string,
    teamId: string,
    repository: string,
  ): Promise<ApiResult<TeamDetail>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "teams", teamId, "repositories"),
      teamDetailCheck,
      { method: "POST", body: { repository } },
    );
  }

  /** Move a member onto a team: it becomes their only team in this course (#214). */
  assignTeam(
    courseId: string,
    teamId: string,
    githubLogin: string,
  ): Promise<ApiResult<TeamDetail>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "teams", teamId, "members"),
      teamDetailCheck,
      { method: "POST", body: { github_login: githubLogin } },
    );
  }

  makeStakeholder(courseId: string, userId: string): Promise<ApiResult<CourseMember>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "members", userId, "stakeholder"),
      memberCheck,
      { method: "POST" },
    );
  }

  listGrants(courseId: string, signal?: AbortSignal): Promise<ApiResult<TeamAccessGrant[]>> {
    return requestJson(this.fetchImpl, this.coursePath(courseId, "grants"), array(grantCheck), {
      signal,
    });
  }

  grantTeamAccess(
    courseId: string,
    teamId: string,
    userId: string,
  ): Promise<ApiResult<TeamAccessGrant>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "teams", teamId, "grants"),
      grantCheck,
      { method: "POST", body: { user_id: userId } },
    );
  }

  revokeTeamAccess(courseId: string, teamId: string, userId: string): Promise<ApiResult<null>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, "teams", teamId, "grants", userId),
      isNull,
      { method: "DELETE" },
    );
  }

  getRequirements(
    courseId: string,
    kind: RequirementKind,
    signal?: AbortSignal,
  ): Promise<ApiResult<RequirementText>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, `${kind}-requirements`),
      requirementTextCheck,
      { signal },
    );
  }

  replaceRequirements(
    courseId: string,
    kind: RequirementKind,
    text: string,
  ): Promise<ApiResult<RequirementText>> {
    return requestJson(
      this.fetchImpl,
      this.coursePath(courseId, `${kind}-requirements`),
      requirementTextCheck,
      { method: "PUT", body: { text } },
    );
  }

  signInUrl(origin: string): string {
    return `${this.baseUrl}/auth/github/login?return_to=${encodeURIComponent(origin)}`;
  }

  signOut(): Promise<ApiResult<null>> {
    return requestJson(this.fetchImpl, `${this.baseUrl}/auth/logout`, isNull, { method: "POST" });
  }
}

/** One roster row as the page sends it; the server checks it and reports the bad rows. */
export interface RosterEntry {
  github_login: string;
  role?: CourseRole;
  team?: string;
}
