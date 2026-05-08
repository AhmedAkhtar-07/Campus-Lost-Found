import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { adminApi } from '../api/admin'
import { useAuth } from '../context/AuthContext'

// UC-19 step 8: fixed reason codes shown to admin on delete.
const REASON_CODES = [
  'Spam',
  'Inappropriate Images',
  'Fraudulent Item',
  'Harassment',
  'Duplicate Post',
  'Other',
]

/**
 * UC-19 step 6: per-item moderation panel rendered on each public detail page
 * when the viewer is an admin. Provides Delete (with reason-code dropdown +
 * optional details), View Creator info, and Cancel/Back to Moderation List.
 */
export default function AdminModerationPanel({ kind, id, ownerId, ownerName, ownerEmail, status, activeRecordsLabel }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState(REASON_CODES[0])
  const [details, setDetails] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState(null)
  const [activity, setActivity] = useState(null)

  // UC-19 alt 7-8: load active-relations summary so we can warn before deletion.
  // Maps page-level "kind" to the admin endpoint segment.
  const apiKind = kind === 'report' ? 'reports' : kind === 'barter' ? 'barters' : 'auctions'

  useEffect(() => {
    if (user?.role !== 'ADMIN') return
    let cancelled = false
    adminApi.contentActivity(apiKind, id)
      .then((d) => { if (!cancelled) setActivity(d) })
      .catch(() => {/* fall back to status-based label */})
    return () => { cancelled = true }
  }, [user?.role, apiKind, id])

  if (user?.role !== 'ADMIN') return null

  // Prefer the precise summary from the backend if it returned anything,
  // else fall back to the rough status-based hint passed from the parent.
  const warningLabel = (activity?.summary && activity.summary.length > 0)
    ? activity.summary
    : activeRecordsLabel

  async function confirmDelete() {
    setBusy(true)
    setError(null)
    try {
      const fullReason = reason === 'Other' && details.trim()
        ? details.trim()
        : (details.trim() ? `${reason}: ${details.trim()}` : reason)
      if (kind === 'report') await adminApi.deleteReport(id, fullReason)
      else if (kind === 'barter') await adminApi.deleteBarter(id, fullReason)
      else if (kind === 'auction') await adminApi.deleteAuction(id, fullReason)
      navigate('/admin/moderation', { replace: true })
    } catch (e) {
      setError(e.response?.data?.message || 'Delete failed.')
    } finally { setBusy(false) }
  }

  return (
    <section className="form-card" style={{ borderColor: 'var(--color-danger, #b00)' }}>
      <span className="eyebrow">Admin moderation</span>
      <p className="small muted" style={{ marginTop: 8 }}>
        Posted by <strong>{ownerName || '—'}</strong>
        {ownerEmail && <> · <span className="small muted">{ownerEmail}</span></>}
      </p>

      {/* UC-19 alt step 7-8: warn admin if there's active activity tied to this content. */}
      {warningLabel && (
        <div className="alert alert--outline" role="status" style={{ marginTop: 12 }}>
          <strong>Active transactions exist:</strong> {warningLabel}
          <br />
          Removing this content will cancel them and notify the involved users.
        </div>
      )}

      {!open ? (
        <div className="cluster" style={{ marginTop: 12 }}>
          <button className="btn btn--sm btn--danger" onClick={() => setOpen(true)}>
            Delete content
          </button>
          {ownerId && (
            <Link to={`/admin/users/${ownerId}`} className="btn btn--ghost btn--sm">
              View creator profile
            </Link>
          )}
          <Link to="/admin/moderation" className="btn btn--ghost btn--sm">
            Cancel — back to moderation list
          </Link>
        </div>
      ) : (
        <div className="stack" style={{ marginTop: 16 }}>
          <div className="field">
            <label>Reason code</label>
            <select className="input" value={reason} onChange={(e) => setReason(e.target.value)}>
              {REASON_CODES.map((r) => (
                <option key={r} value={r}>{r}</option>
              ))}
            </select>
          </div>
          <div className="field">
            <label>Additional details (optional, shown to the owner)</label>
            <textarea className="input" rows={2} maxLength={500}
              value={details} onChange={(e) => setDetails(e.target.value)}
              placeholder={reason === 'Other' ? 'Required when reason is Other.' : ''} />
          </div>
          {error && <div className="alert" role="alert">{error}</div>}
          <div className="cluster">
            <button
              type="button"
              className="btn btn--sm btn--danger"
              disabled={busy || (reason === 'Other' && !details.trim())}
              onClick={() => {
                if (!window.confirm(`Permanently remove this ${kind}? The owner will be notified with the reason "${reason}".`)) return
                confirmDelete()
              }}
            >
              {busy ? 'Removing…' : 'Confirm removal'}
            </button>
            <button
              type="button" className="btn btn--ghost btn--sm"
              disabled={busy}
              onClick={() => { setOpen(false); setDetails(''); setError(null) }}
            >
              Cancel
            </button>
          </div>
        </div>
      )}
    </section>
  )
}
