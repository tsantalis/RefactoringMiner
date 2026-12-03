// AI contribution: 50%
/** The limits the dashboard's forms check before sending, each mirroring the backend's rule. */

/** Same limit as the backend's `MAX_REQUIREMENT_TEXT_LENGTH` in `backend/app/db/models/courses.py`; UX only, the API decides. */
export const REQUIREMENT_TEXT_MAX = 100_000;

/** The length the backend counts: code points after stripping leading and trailing whitespace. */
export function requirementLength(text: string): number {
  return Array.from(text.trim()).length;
}

/** Same limit as the backend's `MAX_TASKS` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const STORY_TASKS_MAX = 15;

/** Same limit as `ProposedStory.acceptance_criteria` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const STORY_CRITERIA_MAX = 10;

/** Same limit as `ProposedTask.title` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const TASK_TITLE_MAX = 200;

/** Same limit as the backend's `STORY_NAME_LIMIT` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const STORY_NAME_MAX = 120;

/** Same limit as the backend's `MIN_IDEAL_HOURS` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const IDEAL_HOURS_MIN = 0.5;

/** Same limit as the backend's `MAX_IDEAL_HOURS` in `backend/app/agents/planning_tickets.py`; UX only, the API decides. */
export const IDEAL_HOURS_MAX = 40;

/** Same limit as the backend's `JoinRequest.join_code` in `backend/app/db/models/courses.py`; UX only, keep the two in step. */
export const JOIN_CODE_MAX = 40;

/** Same limit as the backend's `Name` in `backend/app/db/models/courses.py`; UX only, keep the two in step. */
export const NAME_MAX = 200;

/** Same shape and part limit as the backend's `REPOSITORY_NAME_PATTERN`; UX only, the API decides. */
export const REPOSITORY_NAME = /^[A-Za-z0-9_.-]{1,100}\/[A-Za-z0-9_.-]{1,100}$/;

/** Same limit as `RepositoryLink.repository` in `backend/app/db/models/courses.py`. */
export const REPOSITORY_MAX = 200;

/**
 * Accept what people copy from GitHub: `https://github.com/owner/name`, a `.git` suffix or a
 * trailing slash. The regex above is the final gate; this only does the trimming and stripping.
 */
export function repositoryName(raw: string): string {
  return raw
    .trim()
    .replace(/^(?:https?:\/\/)?(?:www\.)?github\.com\//i, "")
    .replace(/\.git$/i, "")
    .replace(/\/+$/, "");
}

/** Same limit as the backend's `MAX_STORY_POINTS` in `backend/app/github/story_sections.py`; UX only, the API decides. */
export const STORY_POINTS_MAX = 100;
