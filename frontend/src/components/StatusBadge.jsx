import { prettyEnum } from '../api/reports'

const TONE = {
  // Active / in-progress / accepted → green (success)
  ACTIVE: 'badge--success',
  CLAIMED: 'badge--success',
  AWAITING_RECEIPT: 'badge--success',
  IN_AUCTION: 'badge--success',
  AGREED: 'badge--success',
  LIVE: 'badge--success',
  PENDING: 'badge--success',
  ACCEPTED: 'badge--success',
  // Done → green (terminal success)
  RETURNED: 'badge--success',
  COMPLETED: 'badge--success',
  PAID: 'badge--success',
  ENDED: 'badge--success',
  // Negative outcomes → red (danger)
  CANCELLED: 'badge--danger',
  EXPIRED: 'badge--danger',
  REJECTED: 'badge--danger',
  WITHDRAWN: 'badge--danger',
  // Item type (categorical, not a status) → neutral ink
  LOST: 'badge--ink',
  FOUND: 'badge--ink',
}

// Friendlier display labels (enum stays the same on the wire).
// Terminal "both-sides-done" states unify under "Completed" so users always know it's wrapped up.
const LABEL = {
  CLAIMED: 'Claim accepted',
  AWAITING_RECEIPT: 'Awaiting receipt',
  RETURNED: 'Completed',
  IN_AUCTION: 'In auction',
  AGREED: 'Trade agreed',
  COMPLETED: 'Completed',
  LIVE: 'Live',
  ENDED: 'Auction ended',
  // PAID = winner paid but the two-sided handover isn't both-confirmed yet.
  // Don't call this "Completed" — that's reserved for after both sides confirm.
  PAID: 'Awaiting handover',
}

// Per-context overrides. Barter listings call ACTIVE "Open" and AGREED "Accepted" per spec.
const LABEL_BY_KIND = {
  barter: { ACTIVE: 'Open', AGREED: 'Accepted' },
}

export default function StatusBadge({ value, label, kind }) {
  const override = kind && LABEL_BY_KIND[kind] && LABEL_BY_KIND[kind][value]
  return (
    <span className={`badge ${TONE[value] || 'badge--muted'}`}>
      {label || override || LABEL[value] || prettyEnum(value)}
    </span>
  )
}
