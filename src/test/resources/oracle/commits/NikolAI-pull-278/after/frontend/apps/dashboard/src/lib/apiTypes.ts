// AI contribution: 50%
/**
 * The request shapes the dashboard client takes that aren't one generated type. They live apart
 * from `api.ts` so the client file stays within the size limit; views keep importing them from
 * `./api`, which re-exports them.
 */

import type {
  CourseRole,
  CreateTicketsRequest,
  EditSpecRequest,
  EditTicketsRequest,
  EstimateValues,
  PublishSpecRequest,
} from "@nikolai/api-client";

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

/** What a student does with "Fill in" on a story: ask for a suggestion of its empty fields, or
 *  confirm the values to write into them. */
export type FillInAction = { kind: "suggest" } | { kind: "confirm"; values: EstimateValues };

/** One roster row as the page sends it; the server checks it and reports the bad rows. */
export interface RosterEntry {
  github_login: string;
  role?: CourseRole;
  team?: string;
}
