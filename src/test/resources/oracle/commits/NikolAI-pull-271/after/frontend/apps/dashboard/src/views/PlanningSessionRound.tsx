// AI contribution: 50%
/**
 * The round inside a planning session (US-21, #246/#247): the questions NikolAI wrote, the student's
 * options with one marked Recommended and an "Other" box, and the stored reason when a round
 * couldn't be written. Teammates can continue, take over or abandon it; staff and granted
 * stakeholders read it with every control off.
 */

import { useLayoutEffect, useRef, useState } from "react";
import type {
  AnswerInput,
  PlanningAnswerView,
  PlanningQuestionView,
  PlanningRoundView,
  PlanningSessionView,
} from "@nikolai/api-client";
import {
  isAbandonedPlanningSession,
  planningSessionStatusLabel,
  shortId,
  type Active,
} from "../lib/planningSession";

type PlanningSessionProps = {
  active: Active;
  canPlan: boolean;
  viewerId: string;
  onAnswers: (answers: AnswerInput[]) => void;
  onRetry: () => void;
  onNext: () => void;
  onTakeOver: () => void;
  onAbandon: () => void;
  onBack: () => void;
};

export function ActivePlanningSession({
  active,
  canPlan,
  viewerId,
  onAnswers,
  onRetry,
  onNext,
  onTakeOver,
  onAbandon,
  onBack,
}: PlanningSessionProps) {
  const { view } = active;
  const canWrite = canPlan && !isAbandonedPlanningSession(view.status);
  return (
    <div className="card-body">
      <button className="button small" onClick={onBack}>
        Back to planning options
      </button>
      <h4>{view.milestone.title}</h4>
      <p className="muted">
        Driven by {view.driver.login} · {planningSessionStatusLabel(view.status)} · round{" "}
        {view.round.number}
      </p>
      <EarlierRounds view={view} />
      <RoundBody
        view={view}
        canPlan={canWrite}
        onAnswers={onAnswers}
        onRetry={onRetry}
        onNext={onNext}
      />
      {canWrite && (
        <SharingControls
          id={shortId(view.planning_session_id)}
          viewerId={viewerId}
          driverId={view.driver.id}
          onTakeOver={onTakeOver}
          onAbandon={onAbandon}
        />
      )}
    </div>
  );
}

function EarlierRounds({ view }: { view: PlanningSessionView }) {
  const earlier = view.rounds.filter((round) => round.number !== view.round.number);
  if (earlier.length === 0) return null;
  return (
    <>
      <h4>Earlier rounds</h4>
      {earlier.map((round) => (
        <div key={round.number}>
          <h5>Round {round.number}</h5>
          <RoundQuestions round={round} canPlan={false} />
        </div>
      ))}
    </>
  );
}

type RoundBodyProps = {
  view: PlanningSessionView;
  canPlan: boolean;
  onAnswers: (answers: AnswerInput[]) => void;
  onRetry: () => void;
  onNext: () => void;
};

function RoundBody({ view, canPlan, onAnswers, onRetry, onNext }: RoundBodyProps) {
  const { round } = view;
  return (
    <>
      {round.status === "running" && (
        <p>NikolAI is writing round {round.number} of this planning session…</p>
      )}
      {(round.status === "failed" || round.status === "interrupted") && (
        <>
          <p className="error" role="alert">
            NikolAI couldn't write round {round.number}
            {round.failure_reason === null || round.failure_reason === undefined
              ? "."
              : `: ${round.failure_reason}`}
          </p>
          {canPlan && (
            <button className="button" onClick={onRetry}>
              Try writing this round again
            </button>
          )}
        </>
      )}
      {round.status === "completed" && (
        <RoundQuestions key={round.number} round={round} canPlan={canPlan} onSubmit={onAnswers} />
      )}
      {view.status === "writing_spec" && round.questions.length === 0 && (
        <p>NikolAI has no more questions. The interview is ready for a spec.</p>
      )}
      {canPlan && round.status === "completed" && view.status === "interviewing" && (
        <button className="button" onClick={onNext}>
          Ask next round
        </button>
      )}
    </>
  );
}

type AbandonProps = {
  id: string;
  onAbandon: () => void;
};

function AbandonConfirmation({ id, onAbandon }: AbandonProps) {
  const [confirming, setConfirming] = useState(false);
  const cancelRef = useRef<HTMLButtonElement>(null);
  function showConfirmation() {
    setConfirming(true);
  }
  function hideConfirmation() {
    setConfirming(false);
  }
  useLayoutEffect(() => {
    if (confirming) cancelRef.current?.focus();
  }, [confirming]);
  return confirming ? (
    <div
      className="confirm-box"
      role="group"
      aria-label={`Abandon planning session ${id}`}
      onKeyDown={(event) => {
        if (event.key === "Escape") hideConfirmation();
      }}
    >
      <p>
        Abandon this planning session? Its brainstorm issues will be released and it can't be
        reopened.
      </p>
      <div className="confirm-actions">
        <button
          className="button"
          onClick={() => {
            hideConfirmation();
            onAbandon();
          }}
        >
          Abandon
        </button>
        <button className="button" ref={cancelRef} onClick={hideConfirmation}>
          Cancel
        </button>
      </div>
    </div>
  ) : (
    <button className="button small" onClick={showConfirmation}>
      Abandon planning session {id}
    </button>
  );
}

export function SharingControls({
  id,
  viewerId,
  driverId,
  onTakeOver,
  onAbandon,
}: AbandonProps & {
  viewerId: string;
  driverId: string;
  onTakeOver: () => void;
}) {
  return (
    <>
      {viewerId !== driverId && (
        <button className="button small" onClick={onTakeOver}>
          Take over planning session {id}
        </button>
      )}
      <AbandonConfirmation id={id} onAbandon={onAbandon} />
    </>
  );
}

function answerText(
  question: PlanningQuestionView,
  answer: PlanningAnswerView | undefined,
): string {
  if (answer?.free_text) return answer.free_text;
  const option = question.options[(answer?.choice ?? 0) - 1];
  return option ?? "(no answer)";
}

type Draft = { choice: Record<string, number>; other: Record<string, string> };

/** The student's answer per unanswered question: an option number, or text for "Other". */
function submitAnswers(
  round: PlanningRoundView,
  draft: Draft,
  onSubmit: (a: AnswerInput[]) => void,
) {
  const answered = new Set(round.answers.map((answer) => answer.question_id));
  const answers: AnswerInput[] = [];
  for (const question of round.questions) {
    if (answered.has(question.id)) continue;
    const picked = draft.choice[question.id];
    if (picked === question.other_index) {
      const text = (draft.other[question.id] ?? "").trim();
      if (text !== "") answers.push({ question_id: question.id, free_text: text });
    } else if (picked !== undefined) {
      answers.push({ question_id: question.id, choice: picked });
    }
  }
  onSubmit(answers);
}

type RoundProps = {
  round: PlanningRoundView;
  canPlan: boolean;
  onSubmit?: (answers: AnswerInput[]) => void;
};

function RoundQuestions({ round, canPlan, onSubmit }: RoundProps) {
  const [choice, setChoice] = useState<Record<string, number>>({});
  const [other, setOther] = useState<Record<string, string>>({});
  const answered = new Set(round.answers.map((answer) => answer.question_id));
  return (
    <>
      {round.questions.length === 0 && <p className="muted">No questions in this round.</p>}
      {round.questions.map((question) => (
        <Question
          key={question.id}
          question={question}
          answer={round.answers.find((item) => item.question_id === question.id)}
          canPlan={canPlan}
          choice={choice[question.id]}
          other={other[question.id] ?? ""}
          onChoice={(value) => {
            setChoice((current) => ({ ...current, [question.id]: value }));
          }}
          onOther={(text) => {
            setOther((current) => ({ ...current, [question.id]: text }));
          }}
        />
      ))}
      {canPlan &&
        onSubmit !== undefined &&
        round.questions.some((question) => !answered.has(question.id)) && (
          <button
            className="button"
            onClick={() => {
              submitAnswers(round, { choice, other }, onSubmit);
            }}
          >
            Submit answers
          </button>
        )}
    </>
  );
}

type QuestionProps = {
  question: PlanningQuestionView;
  answer: PlanningAnswerView | undefined;
  canPlan: boolean;
  choice: number | undefined;
  other: string;
  onChoice: (value: number) => void;
  onOther: (text: string) => void;
};

function Question(props: QuestionProps) {
  const { question, answer, canPlan } = props;
  return (
    <fieldset className="card-body">
      <legend>{question.text}</legend>
      {answer !== undefined && (
        <p className="muted">
          Answer from {answer.answered_by}: {answerText(question, answer)}
        </p>
      )}
      {answer === undefined && !canPlan && <ReadonlyOptions question={question} />}
      {answer === undefined && canPlan && <AnswerOptions {...props} />}
    </fieldset>
  );
}

function ReadonlyOptions({ question }: { question: PlanningQuestionView }) {
  return (
    <ul>
      {question.options.map((option, index) => (
        <li key={option}>
          {option}
          {index + 1 === question.recommended && <span className="muted"> Recommended</span>}
        </li>
      ))}
    </ul>
  );
}

function AnswerOptions({
  question,
  choice,
  other,
  onChoice,
  onOther,
}: Omit<QuestionProps, "answer" | "canPlan">) {
  return (
    <>
      {question.options.map((option, index) => (
        <div key={option}>
          <label>
            <input
              type="radio"
              name={`question-${question.id}`}
              checked={choice === index + 1}
              onChange={() => {
                onChoice(index + 1);
              }}
            />
            {option}
          </label>
          {index + 1 === question.recommended && <span className="muted">Recommended</span>}
        </div>
      ))}
      <label>
        <input
          type="radio"
          name={`question-${question.id}`}
          aria-label={`Other for ${question.text}`}
          checked={choice === question.other_index}
          onChange={() => {
            onChoice(question.other_index);
          }}
        />
        Other
      </label>
      {choice === question.other_index && (
        <input
          type="text"
          aria-label={`Your answer to ${question.text}`}
          value={other}
          onChange={(event) => {
            onOther(event.target.value);
          }}
        />
      )}
    </>
  );
}
