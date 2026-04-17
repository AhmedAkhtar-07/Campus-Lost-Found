import { useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import PhotoGallery from '../components/PhotoGallery'
import { claimsApi, REJECT_REASONS } from '../api/claims'
import { prettyEnum } from '../api/reports'

export default function ClaimDetail() {
  const { id } = useParams()
  const [claim, setClaim] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [rejectOpen, setRejectOpen] = useState(false)
  const [rejectReason, setRejectReason] = useState('ANSWERS_INCORRECT')

  useEffect(() => { load() }, [id])

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setClaim(await claimsApi.get(id))
    } catch (e) {
      setError(e.response?.data?.message || 'Failed to load claim.')
    } finally {
      setLoading(false)
    }
  }

  async function accept() {
    if (!window.confirm('Accept this claim? Contact details will be shared with the claimant.')) return
    setBusy(true)
    try {
      setClaim(await claimsApi.accept(id))
    } catch (e) {
      setError(e.response?.data?.message || 'Could not accept.')
    } finally {
      setBusy(false)
    }
  }

  async function reject() {
    setBusy(true)
    try {
      setClaim(await claimsApi.reject(id, rejectReason))
      setRejectOpen(false)
    } catch (e) {
      setError(e.response?.data?.message || 'Could not reject.')
    } finally {
      setBusy(false)
    }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  if (!claim) return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/me/claims" className="back-link">← Back to claims</Link>

          <div className="stack-sm">
            <div className="cluster">
              <StatusBadge value={claim.status} />
              <span className="small muted">
                {claim.isFinder ? 'Received claim' : 'Your claim'}
              </span>
            </div>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>
              Claim for <span className="italic-fancy">"{claim.report.title}"</span>
            </h1>
            <p className="muted">
              From <strong>{claim.claimant.name}</strong> to <strong>{claim.finder.name}</strong> ·{' '}
              {new Date(claim.createdAt).toLocaleString()}
            </p>
          </div>

          {error && <div className="alert">{error}</div>}

          {claim.report.photoUrls?.length > 0 && (
            <section className="form-card" style={{ padding: 0, overflow: 'hidden' }}>
              <PhotoGallery urls={claim.report.photoUrls} />
            </section>
          )}

          <section className="form-card">
            <span className="eyebrow">Verification answers</span>
            <ol className="qa-list" style={{ marginTop: 12 }}>
              {claim.qa.map((pair, i) => (
                <li key={i}>
                  <p className="qa-list__q">{pair.question}</p>
                  <p className="qa-list__a">"{pair.answer}"</p>
                </li>
              ))}
            </ol>
          </section>

          {/* Finder actions */}
          {claim.isFinder && claim.status === 'PENDING' && (
            <section className="form-card">
              <span className="eyebrow">Your decision</span>
              <p className="muted small" style={{ marginTop: 4 }}>
                If the answers match what you had in mind, accept. Otherwise reject with a reason.
              </p>
              <div className="cluster" style={{ marginTop: 16 }}>
                <button className="btn btn--pill" onClick={accept} disabled={busy}>
                  {busy ? 'Working…' : 'Accept claim'}
                </button>
                <button
                  className="btn btn--ghost"
                  onClick={() => setRejectOpen((v) => !v)}
                  disabled={busy}
                >
                  Reject…
                </button>
              </div>

              {rejectOpen && (
                <div className="stack" style={{ marginTop: 16 }}>
                  <div className="field">
                    <label htmlFor="reason">Reason</label>
                    <select
                      id="reason"
                      className="input"
                      value={rejectReason}
                      onChange={(e) => setRejectReason(e.target.value)}
                    >
                      {REJECT_REASONS.map((r) => (
                        <option key={r} value={r}>{prettyEnum(r)}</option>
                      ))}
                    </select>
                  </div>
                  <div style={{ display: 'flex', gap: 'var(--s-3)' }}>
                    <button className="btn btn--sm" onClick={reject} disabled={busy}>
                      Confirm rejection
                    </button>
                    <button className="btn btn--ghost btn--sm" onClick={() => setRejectOpen(false)}>
                      Cancel
                    </button>
                  </div>
                </div>
              )}
            </section>
          )}

          {/* Contact reveal after acceptance */}
          {claim.status === 'ACCEPTED' && claim.contacts && (
            <section className="form-card">
              <span className="eyebrow">Contact details</span>
              <p className="muted small" style={{ marginTop: 4, marginBottom: 16 }}>
                The claim is accepted. Use these to arrange the handover.
              </p>
              <dl className="kv">
                <dt>{claim.isFinder ? 'Claimant' : 'You'}</dt>
                <dd>{claim.contacts.claimantEmail}</dd>
                <dt>{claim.isFinder ? 'You' : 'Finder'}</dt>
                <dd>
                  {claim.contacts.finderEmail}
                  {claim.contacts.finderPhone && (
                    <> · {claim.contacts.finderPhone}</>
                  )}
                </dd>
              </dl>
            </section>
          )}

          {/* Rejection reason */}
          {claim.status === 'REJECTED' && claim.rejectionReason && (
            <section className="form-card">
              <span className="eyebrow">Rejected</span>
              <p style={{ marginTop: 12 }}>
                Reason: <strong>{prettyEnum(claim.rejectionReason)}</strong>
              </p>
              {!claim.isFinder && (
                <p className="muted small" style={{ marginTop: 8 }}>
                  You may submit a new claim only if circumstances change.
                </p>
              )}
            </section>
          )}
        </div>
      </main>
    </div>
  )
}
