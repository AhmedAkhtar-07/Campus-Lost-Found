import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'

// UC-20 step 8: fixed reason codes for block.
const BLOCK_REASONS = [
  'Spam Postings',
  'Fraudulent Claims',
  'Abusive Behavior',
  'Multiple Violations',
  'Other',
]

export default function AdminUserDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [u, setU] = useState(null)
  const [blockInfo, setBlockInfo] = useState(null)
  const [loading, setLoading] = useState(true)
  const [err, setErr] = useState(null)
  const [busy, setBusy] = useState(false)

  // Block dialog state
  const [blockOpen, setBlockOpen] = useState(false)
  const [reason, setReason] = useState(BLOCK_REASONS[0])
  const [details, setDetails] = useState('')

  useEffect(() => { load() }, [id])

  async function load() {
    setLoading(true)
    setErr(null)
    try {
      const detail = await adminApi.userDetail(id)
      setU(detail)
      // UC-20 alt step 6: pull the latest BLOCK_USER log so we can render
      // "who blocked, when, reason" on the blocked user's profile.
      if (detail.accountStatus === 'BLOCKED') {
        try { setBlockInfo(await adminApi.blockInfo(id)) }
        catch { setBlockInfo(null) }
      } else {
        setBlockInfo(null)
      }
    } catch (e) {
      const msg = e.response?.status === 404
        ? 'This user no longer exists.'
        : (e.response?.data?.message || 'Failed to load user.')
      setErr(msg)
    } finally { setLoading(false) }
  }

  async function confirmBlock() {
    setBusy(true)
    setErr(null)
    try {
      const fullReason = reason === 'Other' && details.trim()
        ? details.trim()
        : (details.trim() ? `${reason}: ${details.trim()}` : reason)
      await adminApi.block(id, fullReason)
      setBlockOpen(false)
      setDetails('')
      await load()
    } catch (e) {
      setErr(e.response?.data?.message || 'Block failed.')
    } finally { setBusy(false) }
  }

  async function unblock() {
    if (!window.confirm(`Unblock ${u?.name}?`)) return
    setBusy(true)
    try {
      await adminApi.unblock(id)
      await load()
    } catch (e) {
      setErr(e.response?.data?.message || 'Unblock failed.')
    } finally { setBusy(false) }
  }

  if (loading) {
    return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  }
  if (!u) {
    return <div className="page"><TopNav /><main className="container"><div className="alert">{err}</div></main></div>
  }

  const isBlocked = u.accountStatus === 'BLOCKED'

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/admin/users" className="back-link">← Back to user list</Link>

          <div className="stack-sm">
            <span className="eyebrow">User profile</span>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>
              {u.name}
            </h1>
            <p className="muted">
              <span className={isBlocked ? 'tag tag--warn' : 'tag'}>{u.accountStatus}</span>
              {' · '}{u.role}
            </p>
          </div>

          {err && <div className="alert">{err}</div>}

          <section className="form-card">
            <span className="eyebrow">Account details</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Email</dt><dd>{u.email}</dd>
              <dt>Role</dt><dd>{u.role}</dd>
              <dt>Status</dt><dd>{u.accountStatus}</dd>
              <dt>Registration date</dt><dd>{new Date(u.joinDate).toLocaleString()}</dd>
            </dl>
          </section>

          {isBlocked && blockInfo && Object.keys(blockInfo).length > 0 && (
            <section className="form-card" style={{ borderColor: 'var(--color-danger, #b00)' }}>
              <span className="eyebrow">Block details</span>
              <dl className="kv" style={{ marginTop: 12 }}>
                <dt>Blocked by</dt><dd>{blockInfo.adminName || '—'}</dd>
                <dt>Blocked at</dt><dd>{blockInfo.blockedAt ? new Date(blockInfo.blockedAt).toLocaleString() : '—'}</dd>
                <dt>Reason</dt><dd>{blockInfo.reason || '—'}</dd>
              </dl>
            </section>
          )}

          <section className="form-card">
            <span className="eyebrow">Activity</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Reports created</dt><dd>{u.reportsCreated}</dd>
              <dt>Barters posted</dt><dd>{u.bartersPosted}</dd>
              <dt>Auction activity</dt><dd>{u.auctionsStarted}</dd>
              <dt>Bids placed</dt><dd>{u.bidsPlaced}</dd>
              <dt>Claims submitted</dt><dd>{u.claimsSubmitted}</dd>
              <dt>Flags / admin actions</dt><dd>{u.flagsAgainstUser}</dd>
            </dl>
          </section>

          {u.role !== 'ADMIN' && (
            <section className="form-card" style={{ borderColor: 'var(--color-danger, #b00)' }}>
              <span className="eyebrow">Moderation</span>
              {isBlocked ? (
                <div className="cluster" style={{ marginTop: 12 }}>
                  <button className="btn btn--sm" onClick={unblock} disabled={busy}>
                    {busy ? 'Working…' : 'Unblock user'}
                  </button>
                </div>
              ) : !blockOpen ? (
                <div className="cluster" style={{ marginTop: 12 }}>
                  <button className="btn btn--sm btn--danger" onClick={() => setBlockOpen(true)}>
                    Block user
                  </button>
                </div>
              ) : (
                <div className="stack" style={{ marginTop: 16 }}>
                  <div className="field">
                    <label>Reason code</label>
                    <select className="input" value={reason}
                      onChange={(e) => setReason(e.target.value)}>
                      {BLOCK_REASONS.map((r) => (
                        <option key={r} value={r}>{r}</option>
                      ))}
                    </select>
                  </div>
                  <div className="field">
                    <label>Additional details (optional, shown to the user)</label>
                    <textarea className="input" rows={2} maxLength={500}
                      value={details} onChange={(e) => setDetails(e.target.value)}
                      placeholder={reason === 'Other' ? 'Required when reason is Other.' : ''} />
                  </div>
                  <div className="cluster">
                    <button className="btn btn--sm btn--danger"
                      disabled={busy || (reason === 'Other' && !details.trim())}
                      onClick={() => {
                        if (!window.confirm(`Block ${u.name}? They will be notified with reason "${reason}".`)) return
                        confirmBlock()
                      }}
                    >{busy ? 'Blocking…' : 'Confirm block'}</button>
                    <button className="btn btn--ghost btn--sm" disabled={busy}
                      onClick={() => { setBlockOpen(false); setDetails('') }}>
                      Cancel
                    </button>
                  </div>
                </div>
              )}
            </section>
          )}
        </div>
      </main>
    </div>
  )
}
