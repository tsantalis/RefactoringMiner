// AI contribution: 50%
/**
 * One user story in the User stories card (#252): its estimates, "Fill in" for the fields it left
 * empty, the suggestion in a table the student edits, and what confirming it wrote. Nothing reaches
 * GitHub until "Write to GitHub", and the server writes only fields that are still empty. Once
 * written, it says where the values went on the Projects boards, or shows them to copy (#253).
 */

import { useState } from "react";
import type { EstimateValues, FillInView, StoryEstimatesView } from "@nikolai/api-client";
import type { DashboardClient } from "../lib/api";
import {
  LEVELS,
  confirmBody,
  draftFrom,
  draftProblem,
  estimatesLine,
  hasEmptyFields,
  isEmpty,
  isPending,
  nothingToFill,
  valuesSummary,
  withTaskHours,
  type FillInDraft,
} from "../lib/fillIn";
import { IDEAL_HOURS_MAX, IDEAL_HOURS_MIN, STORY_POINTS_MAX } from "../lib/inputLimits";
import { useAction } from "../lib/useAction";
import { FillInBoard } from "./FillInBoard";

const MESSAGES = {
  forbidden: "Only the team's students can fill in a story's estimates.",
  notFound: "This issue is no longer a user story on GitHub.",
};

export interface StoryProps {
  client: DashboardClient;
  repository: [owner: string, repo: string];
  story: StoryEstimatesView;
  canPlan: boolean;
  onSignedOut: () => void;
  /** The story as the server answered a fill-in or a confirm. */
  onChange: (story: StoryEstimatesView) => void;
  /** Load the milestone's stories again, to see a suggestion or write finish. */
  onReload: () => void;
}

export function FillInStory(props: StoryProps) {
  const { story } = props;
  const fillIn = story.fill_in;
  const nothingEmpty = !hasEmptyFields(story.empty);
  return (
    <li className="fill-in-story">
      <a href={story.url} target="_blank" rel="noreferrer">
        #{story.number} {story.title}
      </a>
      <p className="muted">{estimatesLine(story.estimates)}</p>
      {fillIn !== null && <FillInProgress fillIn={fillIn} onReload={props.onReload} />}
      {nothingEmpty && fillIn?.status !== "written" && (
        <p className="muted">{nothingToFill(story.empty)}</p>
      )}
      {!nothingEmpty && !isPending(fillIn) && (
        <FillInButton {...props} again={fillIn?.status === "completed"} />
      )}
      {fillIn?.status === "completed" && fillIn.suggestion !== null && (
        <FillInTable
          key={JSON.stringify(fillIn.suggestion)}
          {...props}
          suggestion={fillIn.suggestion}
        />
      )}
    </li>
  );
}

/** "Fill in": ask NikolAI for the story's empty fields, or ask again for a new suggestion. */
function FillInButton(props: StoryProps & { again: boolean }) {
  const { client, repository, story, canPlan, onSignedOut, onChange, again } = props;
  const suggest = useAction<StoryEstimatesView>(MESSAGES, onChange, onSignedOut);
  return (
    <>
      <button
        className="button small"
        aria-label={`Fill in ${story.title}`}
        disabled={!canPlan || suggest.busy}
        onClick={() =>
          void suggest.run(() => client.fillIn([...repository, story.number], { kind: "suggest" }))
        }
      >
        {suggest.busy ? "Suggesting…" : again ? "Suggest again" : "Fill in"}
      </button>
      {suggest.error !== null && (
        <p className="error" role="alert">
          {suggest.error}
        </p>
      )}
    </>
  );
}

/** What happened to the story's latest suggestion, when there is something to say. */
function FillInProgress({ fillIn, onReload }: { fillIn: FillInView; onReload: () => void }) {
  if (fillIn.status === "running" || fillIn.status === "writing") {
    const doing = fillIn.status === "running" ? "suggesting values" : "writing the values";
    return (
      <p className="muted">
        NikolAI is {doing}…{" "}
        <button className="button small" onClick={onReload}>
          Check again
        </button>
      </p>
    );
  }
  if (fillIn.status === "failed") {
    return (
      <p className="error" role="alert">
        NikolAI couldn't suggest values. {fillIn.failure_reason}
      </p>
    );
  }
  if (fillIn.status === "interrupted") {
    return <p className="muted">The last suggestion was interrupted. Fill in again.</p>;
  }
  if (fillIn.status !== "written" || fillIn.written === null) return null;
  return (
    <>
      <WrittenSummary written={fillIn.written} kept={fillIn.kept} />
      {fillIn.board != null && <FillInBoard board={fillIn.board} />}
    </>
  );
}

function WrittenSummary({
  written,
  kept,
}: {
  written: EstimateValues;
  kept: EstimateValues | null;
}) {
  return (
    <>
      <p>
        {isEmpty(written)
          ? "Nothing was written: each field was filled on GitHub first, or its task is gone."
          : `Written to GitHub: ${valuesSummary(written)}.`}
      </p>
      {kept !== null && !isEmpty(kept) && (
        <p className="muted">
          Left as they were, because the field was filled on GitHub first or the task is no longer
          listed: {valuesSummary(kept)}.
        </p>
      )}
    </>
  );
}

/** The suggestion as a table the student edits; a cleared value isn't written. */
function FillInTable(props: StoryProps & { suggestion: EstimateValues }) {
  const { client, repository, story, suggestion, canPlan, onSignedOut, onChange } = props;
  const [draft, setDraft] = useState<FillInDraft>(() => draftFrom(suggestion));
  const confirm = useAction<StoryEstimatesView>(MESSAGES, onChange, onSignedOut);
  const problem = draftProblem(draft);
  const write = () =>
    confirm.run(() =>
      client.fillIn([...repository, story.number], {
        kind: "confirm",
        values: confirmBody(draft, suggestion),
      }),
    );
  return (
    <div className="fill-in-suggestion">
      <table aria-label={`Suggested estimates of ${story.title}`}>
        <thead>
          <tr>
            <th scope="col">Field</th>
            <th scope="col">Value to write</th>
          </tr>
        </thead>
        <tbody>
          <SuggestionRows
            suggestion={suggestion}
            draft={draft}
            canPlan={canPlan}
            onDraft={setDraft}
          />
        </tbody>
      </table>
      {problem !== null && <p className="muted">{problem}</p>}
      <button
        className="button"
        disabled={!canPlan || confirm.busy || problem !== null}
        onClick={() => void write()}
      >
        {confirm.busy ? "Writing…" : "Write to GitHub"}
      </button>
      {confirm.error !== null && (
        <p className="error" role="alert">
          {confirm.error}
        </p>
      )}
    </div>
  );
}

interface RowsProps {
  suggestion: EstimateValues;
  draft: FillInDraft;
  canPlan: boolean;
  onDraft: (draft: FillInDraft) => void;
}

/** One row per suggested field, each task's ideal time last. */
function SuggestionRows({ suggestion, draft, canPlan, onDraft }: RowsProps) {
  return (
    <>
      {suggestion.story_points != null && <StoryPointsRow {...{ draft, canPlan, onDraft }} />}
      {suggestion.priority != null && (
        <LevelRow field="priority" {...{ draft, canPlan, onDraft }} />
      )}
      {suggestion.risk != null && <LevelRow field="risk" {...{ draft, canPlan, onDraft }} />}
      {/* A row stands for a position in the suggestion, which doesn't change while edited. */}
      {(suggestion.tasks ?? []).map((task, index) => (
        <TaskRow key={index} index={index} text={task.text} {...{ draft, canPlan, onDraft }} />
      ))}
    </>
  );
}

function StoryPointsRow({ draft, canPlan, onDraft }: Omit<RowsProps, "suggestion">) {
  return (
    <tr>
      <th scope="row">Story points</th>
      <td>
        <input
          aria-label="Story points"
          type="number"
          min={1}
          max={STORY_POINTS_MAX}
          step={1}
          value={draft.story_points ?? ""}
          readOnly={!canPlan}
          onChange={(event) => {
            const value = event.target.value;
            onDraft({ ...draft, story_points: value === "" ? null : Number(value) });
          }}
        />
      </td>
    </tr>
  );
}

/** Task `index`'s ideal time; clearing the box leaves its time out of the write. */
function TaskRow({
  index,
  text,
  draft,
  canPlan,
  onDraft,
}: Omit<RowsProps, "suggestion"> & { index: number; text: string }) {
  return (
    <tr>
      <th scope="row">{text}</th>
      <td>
        <input
          aria-label={`Ideal hours of task ${String(index + 1)}, ${text}`}
          type="number"
          min={IDEAL_HOURS_MIN}
          max={IDEAL_HOURS_MAX}
          step={0.5}
          value={draft.hours[index] ?? ""}
          readOnly={!canPlan}
          onChange={(event) => {
            onDraft(withTaskHours(draft, index, event.target.value));
          }}
        />{" "}
        h
      </td>
    </tr>
  );
}

function LevelRow({
  field,
  draft,
  canPlan,
  onDraft,
}: Omit<RowsProps, "suggestion"> & { field: "priority" | "risk" }) {
  const label = field === "priority" ? "Priority" : "Risk";
  return (
    <tr>
      <th scope="row">{label}</th>
      <td>
        <select
          aria-label={label}
          value={draft[field] ?? ""}
          disabled={!canPlan}
          onChange={(event) => {
            const value = LEVELS.find((level) => level === event.target.value) ?? null;
            onDraft({ ...draft, [field]: value });
          }}
        >
          <option value="">Don't write</option>
          {LEVELS.map((level) => (
            <option key={level} value={level}>
              {level}
            </option>
          ))}
        </select>
      </td>
    </tr>
  );
}
