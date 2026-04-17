import { prettyEnum } from '../api/reports'

const TONE = {
  ACTIVE: 'badge--ink',
  CLAIMED: 'badge--ink',
  RETURNED: 'badge--success',
  CANCELLED: 'badge--muted',
  EXPIRED: 'badge--muted',
  IN_AUCTION: 'badge--ink',
  AGREED: 'badge--ink',
  COMPLETED: 'badge--success',
  LIVE: 'badge--ink',
  ENDED: 'badge--ink',
  PAID: 'badge--success',
  LOST: 'badge--ink',
  FOUND: 'badge--ink',
  PENDING: 'badge--ink',
  ACCEPTED: 'badge--success',
  REJECTED: 'badge--muted',
  WITHDRAWN: 'badge--muted',
}

// Friendlier display labels (enum stays the same on the wire).
const LABEL = {
  CLAIMED: 'Claim accepted',
  RETURNED: 'Handed over',
  IN_AUCTION: 'In auction',
  AGREED: 'Trade agreed',
  COMPLETED: 'Completed',
  LIVE: 'Live',
  ENDED: 'Auction ended',
  PAID: 'Paid',
}

export default function StatusBadge({ value, label }) {
  return (
    <span className={`badge ${TONE[value] || 'badge--muted'}`}>
      {label || LABEL[value] || prettyEnum(value)}
    </span>
  )
}
