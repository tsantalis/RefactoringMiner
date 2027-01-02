// AI contribution: 50%
/**
 * Who takes a proposed story (#250): tap a teammate's face, or tap it again to clear it. Past a
 * handful of students the faces no longer fit beside the story, so a list takes their place.
 */

import { Avatar } from "./Avatar";

const FACES_MAX = 6;

type Props = {
  story: string;
  /** The team's students, as the ticket choices list them. */
  students: readonly string[];
  current: string | null;
  suggested: string | null;
  disabled: boolean;
  onPick: (login: string | null) => void;
};

export function AssigneePicker({ story, students, current, suggested, disabled, onPick }: Props) {
  // Keep a saved assignee visible before the choices load, or after they left the team.
  const logins = current === null || students.includes(current) ? students : [current, ...students];
  const label = `Assignee of ${story}`;
  if (logins.length > FACES_MAX) {
    return (
      <select
        aria-label={label}
        value={current ?? ""}
        disabled={disabled}
        onChange={(event) => {
          onPick(event.target.value || null);
        }}
      >
        <option value="">No assignee</option>
        {logins.map((login) => (
          <option key={login} value={login}>
            {login}
          </option>
        ))}
      </select>
    );
  }
  return (
    <div className="faces" role="group" aria-label={label}>
      {logins.map((login) => (
        <button
          key={login}
          type="button"
          className={login === suggested ? "face suggested" : "face"}
          title={login === suggested ? `${login} (suggested)` : login}
          aria-label={login}
          aria-pressed={login === current}
          disabled={disabled}
          onClick={() => {
            onPick(login === current ? null : login);
          }}
        >
          <Avatar login={login} faded={login !== current} />
        </button>
      ))}
    </div>
  );
}
