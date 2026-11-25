import React from 'react';
import { Link } from 'react-router';

import { IconDefinition } from '@fortawesome/fontawesome-svg-core';
import {
  faClipboardCheck,
  faFileLines,
  faMagnifyingGlass,
  faPen,
  faShieldHalved,
  faSquareCheck,
  faUsers,
} from '@fortawesome/free-solid-svg-icons';
import { FontAwesomeIcon } from '@fortawesome/react-fontawesome';

import { IClaim } from 'app/shared/model/claim.model';
import { perilWords, statusWords } from 'app/shared/util/claims-desk';

import { claimToReview } from './home-summary';

export interface ITask {
  title: string;
  line: string;
  icon: IconDefinition;
  tint: 'blue' | 'green' | 'amber' | 'purple';
  to: string;
  /** The claim it applies to, or the invitation to pick one from the list. */
  target?: string;
}

const PICK = 'Pick a claim';

/** An adjuster's common tasks; the first goes to the claim to start on, the others to the list to pick one. */
export const adjusterTasks = (claims: readonly IClaim[]): ITask[] => {
  const review = claimToReview(claims);
  return [
    {
      title: 'Review a new claim',
      line: 'Read the file with the agent and see where it stands.',
      icon: faFileLines,
      tint: 'blue',
      to: review ? `/claim/${review.id}` : '/claim',
      target: review ? `${review.claimNumber} · ${perilWords(review.peril)}, ${statusWords(review.status).toLowerCase()}` : PICK,
    },
    {
      title: 'Is it covered?',
      line: 'Check a claim against the HomeGuard policy wording, clause by clause.',
      icon: faShieldHalved,
      tint: 'green',
      to: '/claim',
      target: PICK,
    },
    {
      title: "What's missing?",
      line: 'Find the evidence a claim still needs before it can be decided.',
      icon: faMagnifyingGlass,
      tint: 'amber',
      to: '/claim',
      target: PICK,
    },
    {
      title: 'Draft a decision',
      line: 'The agent writes the recommendation memo; you decide.',
      icon: faPen,
      tint: 'purple',
      to: '/claim',
      target: PICK,
    },
  ];
};

/** A supervisor's common tasks; approvals open the claim waiting for one, when there is one. */
export const supervisorTasks = (approvalClaimId?: number): ITask[] => [
  {
    title: 'Approvals',
    line: "Decisions above an adjuster's limit, in the conversation that asked.",
    icon: faSquareCheck,
    tint: 'amber',
    to: approvalClaimId === undefined ? '/claim' : `/claim/${approvalClaimId}`,
  },
  {
    title: "Your team's claims",
    line: 'Who has what, and where each one stands.',
    icon: faUsers,
    tint: 'blue',
    to: '/claim',
  },
  {
    title: 'Check a decision',
    line: "Read a claim's draft and the clauses it relies on.",
    icon: faClipboardCheck,
    tint: 'green',
    to: '/claim',
    target: PICK,
  },
];

export const TaskCards = ({ tasks }: { tasks: readonly ITask[] }) => (
  <section aria-label="Common tasks" className="cd-task-grid">
    {tasks.map(task => (
      <Link key={task.title} to={task.to} className="cd-card cd-task" data-cy="homeTask">
        <span className={`cd-icon-tile cd-tint-${task.tint}`}>
          <FontAwesomeIcon icon={task.icon} aria-hidden="true" />
        </span>
        <span className="cd-task-title">{task.title}</span>
        <span className="cd-muted cd-task-line">{task.line}</span>
        {task.target && <span className="cd-task-target">{task.target}</span>}
      </Link>
    ))}
  </section>
);

export default TaskCards;
