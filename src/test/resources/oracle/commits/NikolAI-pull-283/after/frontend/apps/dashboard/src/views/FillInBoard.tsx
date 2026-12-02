// AI contribution: 50%
/**
 * Where a confirmed "Fill in" went on the Projects boards (#253): the boards NikolAI set the values
 * on, the fields a board already had, and the values left for the student to copy onto the board,
 * with why NikolAI couldn't set them.
 */

import type { BoardEstimates, EstimateValues } from "@nikolai/api-client";
import { ESTIMATE_FIELDS, FIELD_LABELS, type EstimateField } from "../lib/fillIn";

const REASONS: Record<NonNullable<BoardEstimates["reason"]>, string> = {
  not_on_board: "This story isn't on a Projects board.",
  no_board:
    "NikolAI can't reach a Projects board this story is on: it sets fields only on a board " +
    "whose organization gave the NikolAI App the Projects permission.",
  fields_missing: "The board has no field or option for these values.",
  failed: "GitHub didn't let NikolAI set these values on the board.",
};

function fieldList(fields: EstimateField[]): string {
  return fields.map((field) => FIELD_LABELS[field].toLowerCase()).join(", ");
}

/** The single values to copy, each with its field's name. */
function copyRows(values: EstimateValues): [string, string][] {
  const rows: [string, string][] = [];
  for (const field of ESTIMATE_FIELDS) {
    const value = values[field];
    if (value != null) rows.push([FIELD_LABELS[field], String(value)]);
  }
  return rows;
}

export function FillInBoard({ board }: { board: BoardEstimates }) {
  const rows = copyRows(board.to_copy);
  return (
    <>
      {board.boards.map((each) => (
        <div key={each.url}>
          {each.written.length > 0 && (
            <p>
              Set on the board{" "}
              <a href={each.url} target="_blank" rel="noreferrer">
                {each.title}
              </a>
              : {fieldList(each.written)}.
            </p>
          )}
          {each.kept.length > 0 && (
            <p className="muted">
              Left as the board {each.title} had them: {fieldList(each.kept)}.
            </p>
          )}
        </div>
      ))}
      {rows.length > 0 && (
        <section aria-label="Values to copy onto the board">
          <p className="muted">
            {board.reason !== null && `${REASONS[board.reason]} `}Copy them onto the board:
          </p>
          <dl>
            {rows.map(([label, value]) => (
              <div key={label}>
                <dt>{label}</dt>
                <dd>{value}</dd>
              </div>
            ))}
          </dl>
        </section>
      )}
    </>
  );
}
