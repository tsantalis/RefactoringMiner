// AI contribution: 50%
/**
 * What the planning page reads about one milestone: its user stories with their estimates
 * (#252) and its burndown (#254). Kept beside the dashboard client so its own file stays within
 * the size limit; `DashboardClient.milestones` is the one instance, sharing the client's `fetch`.
 */

import {
  requestJson,
  type ApiResult,
  type Burndown,
  type FetchLike,
  type MilestoneStories,
} from "@nikolai/api-client";
import { burndownCheck, milestoneStoriesCheck } from "./apiSchemas";

/** Builds `/api/repos/{owner}/{repo}/...` for the given parts. */
type RepoPath = (owner: string, repo: string, ...rest: string[]) => string;

export class MilestoneClient {
  constructor(
    private readonly repoPath: RepoPath,
    private readonly fetchImpl: FetchLike,
  ) {}

  private path(owner: string, repo: string, milestone: number, what: string): string {
    return this.repoPath(owner, repo, "planning", "milestones", String(milestone), what);
  }

  /** `GET .../planning/milestones/{n}/stories`: the milestone's user stories, their estimates
   *  and the fields each one left empty. */
  stories(
    owner: string,
    repo: string,
    milestone: number,
    signal?: AbortSignal,
  ): Promise<ApiResult<MilestoneStories>> {
    return requestJson(
      this.fetchImpl,
      this.path(owner, repo, milestone, "stories"),
      milestoneStoriesCheck,
      { signal },
    );
  }

  /** `GET .../planning/milestones/{n}/burndown`: open and total points per day, the scope
   *  jumps, the ideal line and the stories without points. */
  burndown(
    owner: string,
    repo: string,
    milestone: number,
    signal?: AbortSignal,
  ): Promise<ApiResult<Burndown>> {
    return requestJson(
      this.fetchImpl,
      this.path(owner, repo, milestone, "burndown"),
      burndownCheck,
      {
        signal,
      },
    );
  }
}
