import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import PhotoGallery from '../components/PhotoGallery'
import AdminModerationPanel from '../components/AdminModerationPanel'
import { useAuth } from '../context/AuthContext'
import { reportsApi, prettyEnum } from '../api/reports'
import { claimsApi, REJECT_REASONS } from '../api/claims'
import { auctionsApi } from '../api/auctions'

function statusBannerFor(r, data) {
  if (r.status === 'CLAIMED') {
    if (data?.isOwner) {
      return `Claim accepted. The claimant's contact details are shown on their claim below — reach out to arrange the handover, then mark it as handed over.`
    }
    if (data?.viewerIsAcceptedClaimant) {
      return `Your claim was accepted. Contact details are on your claim page — use them to arrange the handover.`
    }
    return `A claim has been accepted on this item.`
  }
  if (r.status === 'AWAITING_RECEIPT') {
    if (data?.isOwner) {
      if (data.finderConfirmed && !data.claimantConfirmed) {
        return `You marked this as handed over. Waiting for the claimant to confirm receipt.`
      }
      if (!data.finderConfirmed && data.claimantConfirmed) {
        return `The claimant has confirmed receipt. Confirm you've handed it over to close the loop.`
      }
      return `Handover in progress.`
    }
    if (data?.viewerIsAcceptedClaimant) {
      if (data.claimantConfirmed && !data.finderConfirmed) {
        return `You confirmed receipt. Waiting for the finder to confirm handover before this is fully resolved.`
      }
      if (!data.claimantConfirmed && data.finderConfirmed) {
        return `The finder marked this as handed over. Confirm receipt once the item is in your hands.`
      }
      return `Handover in progress.`
    }
    return `Handover in progress between the finder and claimant.`
  }
  if (r.status === 'RETURNED') {
    return r.type === 'FOUND'
      ? `This item has been handed over to its owner.`
      : `This item has been recovered by its owner.`
  }
  if (r.status === 'CANCELLED') {
    return `This report was cancelled by its owner.`
  }
  if (r.status === 'EXPIRED') {
    return `This report has expired and is no longer active.`
  }
  if (r.status === 'IN_AUCTION') {
    return `This item has moved to auction.`
  }
  return null
}

export default function ReportDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const location = useLocation()
  const { user } = useAuth()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [flash, setFlash] = useState(location.state?.flash || null)

  useEffect(() => { load() }, [id])

  // Clear router state so the flash doesn't reappear on refresh / back-nav.
  useEffect(() => {
    if (location.state?.flash) {
      navigate(location.pathname, { replace: true, state: {} })
      const t = setTimeout(() => setFlash(null), 5000)
      return () => clearTimeout(t)
    }
  }, [])

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setData(await reportsApi.get(id))
    } catch (e) {
      // UC-09 alt 5: notification may link to deleted content — give a clean message.
      const msg = e.response?.status === 404
        ? 'This item is no longer available — it may have been removed by its owner or by an admin.'
        : (e.response?.data?.message || 'Failed to load report.')
      setError(msg)
    } finally {
      setLoading(false)
    }
  }

  async function setStatus(status, confirmText) {
    if (confirmText && !window.confirm(confirmText)) return
    setBusy(true)
    try {
      await reportsApi.setStatus(id, status)
      await load()
    } catch (e) {
      setError(e.response?.data?.message || 'Status update failed.')
    } finally {
      setBusy(false)
    }
  }

  async function acceptClaim(claimId) {
    if (!window.confirm('Accept this claim? Contact details will be shared with the claimant.')) return
    setBusy(true)
    try {
      await claimsApi.accept(claimId)
      await load()
    } catch (e) {
      setError(e.response?.data?.message || 'Could not accept claim.')
    } finally {
      setBusy(false)
    }
  }

  async function rejectClaim(claimId, reason) {
    setBusy(true)
    try {
      await claimsApi.reject(claimId, reason)
      await load()
    } catch (e) {
      setError(e.response?.data?.message || 'Could not reject claim.')
    } finally {
      setBusy(false)
    }
  }


  if (loading) {
    return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  }
  if (error && !data) {
    return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>
  }

  const r = data.report
  const canManage = data.isOwner && (r.status === 'ACTIVE' || r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT')
  const isStudent = user?.role === 'STUDENT'
  const canRespondAsFinder = !data.isOwner && isStudent && r.type === 'LOST' && r.status === 'ACTIVE' && !data.viewerHasResponded
  const alreadyResponded = !data.isOwner && isStudent && r.type === 'LOST' && data.viewerHasResponded
  const viewerClaimStatus = data.viewerClaimStatus || null
  const canClaim = !data.isOwner && isStudent && r.type === 'FOUND' && r.status === 'ACTIVE' && viewerClaimStatus === null

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/browse" className="back-link">← Back to feed</Link>

          <div className="stack-sm">
            <div className="cluster">
              <StatusBadge value={r.type} />
              <StatusBadge value={r.status} />
            </div>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>{r.title}</h1>
            <p className="muted">
              Posted by <strong>{r.ownerName}</strong> · {new Date(r.createdAt).toLocaleString()}
            </p>
          </div>

          {flash && <div className="alert alert--outline" role="status">✓ {flash}</div>}
          {error && <div className="alert">{error}</div>}

          <AdminModerationPanel kind="report" id={r.id}
            ownerId={r.ownerId}
            ownerName={r.ownerName} ownerEmail={data.contactEmail}
            status={r.status}
            activeRecordsLabel={
              data.incomingClaims?.filter((c) => c.status === 'PENDING' || c.status === 'ACCEPTED').length > 0
                ? `${data.incomingClaims.filter((c) => c.status === 'PENDING' || c.status === 'ACCEPTED').length} pending/accepted claim(s)`
                : (r.status === 'IN_AUCTION' ? 'Linked to a live auction' : null)
            } />

          {statusBannerFor(r, data) && (
            <div className="alert alert--outline" role="status">
              {statusBannerFor(r, data)}
            </div>
          )}

          {r.photoUrls?.length > 0 && (
            <section className="form-card" style={{ padding: 0, overflow: 'hidden' }}>
              <PhotoGallery urls={r.photoUrls} />
            </section>
          )}

          <section className="form-card">
            <span className="eyebrow">Item details</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Category</dt><dd>{prettyEnum(r.category)}</dd>
              <dt>{r.type === 'FOUND' ? 'Found at' : 'Last seen at'}</dt><dd>{r.location}</dd>
              <dt>{r.type === 'FOUND' ? 'Found on' : 'Lost on'}</dt><dd>{new Date(r.itemDate).toLocaleString()}</dd>
              <dt>Contact via</dt><dd>{prettyEnum(r.contactPreference)}</dd>
            </dl>

            <hr className="divider divider--faint" />

            <span className="eyebrow">Description</span>
            <p style={{ whiteSpace: 'pre-wrap', marginTop: 12 }}>{r.description}</p>
          </section>


          {/* Claim CTA for non-owner students viewing a FOUND item */}
          {canClaim && (
            <section className="form-card">
              <span className="eyebrow">Is this yours?</span>
              <h2 style={{ fontSize: 'var(--fs-md)', marginTop: 8, marginBottom: 8 }}>
                Request <span className="italic-fancy">claim</span>
              </h2>
              <p className="muted small" style={{ marginBottom: 16 }}>
                Answer the finder's verification questions. If they accept, you'll both receive each other's contact details.
              </p>
              <Link to={`/reports/${r.id}/claim`} className="btn btn--pill btn--sm">
                Request claim
              </Link>
            </section>
          )}

          {!data.isOwner && isStudent && r.type === 'FOUND' && viewerClaimStatus === 'PENDING' && (
            <section className="form-card">
              <span className="eyebrow">You've claimed this item — awaiting finder's decision</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                The finder will review your verification answers. You'll see the outcome on your claim page.
              </p>
              <Link to="/me/claims" className="btn btn--ghost btn--sm">View my claims</Link>
            </section>
          )}

          {!data.isOwner && isStudent && r.type === 'FOUND' && viewerClaimStatus === 'ACCEPTED'
            && (r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT') && (
            <section className="form-card">
              <span className="eyebrow">Your claim was accepted</span>
              {data.claimantConfirmed ? (
                <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                  You confirmed receipt. {data.finderConfirmed
                    ? 'Both parties have confirmed — handover is complete.'
                    : 'Waiting for the finder to confirm handover before this is fully resolved.'}
                </p>
              ) : (
                <>
                  <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                    {data.finderConfirmed
                      ? 'The finder marked this as handed over. Once you have the item in hand, confirm receipt to close the loop.'
                      : 'Contact details are on your claim page. Mark as received once the item is in your hands — both parties must confirm to fully resolve this.'}
                  </p>
                  <div className="cluster">
                    <button
                      className="btn btn--pill btn--sm" disabled={busy}
                      onClick={async () => {
                        if (!window.confirm('Confirm you have received this item?')) return
                        try {
                          setBusy(true)
                          await reportsApi.confirmReceipt(r.id)
                          const fresh = await reportsApi.get(r.id)
                          setData(fresh)
                        } catch (e) {
                          setError(e.response?.data?.message || 'Could not confirm receipt.')
                        } finally {
                          setBusy(false)
                        }
                      }}
                    >
                      Mark as received
                    </button>
                    {data.acceptedClaimId && (
                      <button
                        className="btn btn--ghost btn--danger btn--sm" disabled={busy}
                        onClick={async () => {
                          if (!window.confirm('Mark this as not received? The post will be cancelled and the deal closed.')) return
                          try {
                            setBusy(true)
                            await claimsApi.markNotReceived(data.acceptedClaimId)
                            setData(await reportsApi.get(r.id))
                          } catch (e) {
                            setError(e.response?.data?.message || e.message || 'Could not mark as not received.')
                          } finally {
                            setBusy(false)
                          }
                        }}
                      >
                        Mark as not received
                      </button>
                    )}
                    <Link to="/me/claims" className="btn btn--ghost btn--sm">Go to my claim</Link>
                  </div>
                </>
              )}
            </section>
          )}

          {!data.isOwner && isStudent && r.type === 'FOUND' && viewerClaimStatus === 'REJECTED' && (
            <section className="form-card">
              <span className="eyebrow">Your claim on this item was rejected</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                The finder didn't accept your answers. You can't submit another claim on this item.
              </p>
              <Link to="/me/claims" className="btn btn--ghost btn--sm">See the rejection reason</Link>
            </section>
          )}


          {/* Reverse-claim CTA for non-owner students viewing a LOST item */}
          {canRespondAsFinder && (
            <section className="form-card">
              <span className="eyebrow">Recognise this?</span>
              <h2 style={{ fontSize: 'var(--fs-md)', marginTop: 8, marginBottom: 8 }}>
                Have you <span className="italic-fancy">found</span> this item?
              </h2>
              <p className="muted small" style={{ marginBottom: 16 }}>
                File a found report — the owner will see it in their match suggestions and can verify with you.
              </p>
              <Link
                to={`/reports/new?type=FOUND&prefillFrom=${r.id}`}
                className="btn btn--pill btn--sm"
              >
                I have this — report as found
              </Link>
            </section>
          )}

          {alreadyResponded && (
            <section className="form-card">
              <span className="eyebrow">You've already reported this as found</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                Your found report is linked to this lost item. Track it in <strong>My reports</strong>.
              </p>
              <Link to="/me/reports" className="btn btn--ghost btn--sm">View my reports</Link>
            </section>
          )}

          {/* Owner-only: contact details + private verification questions */}
          {data.isOwner && (data.contactEmail || data.contactPhone) && (
            <section className="form-card">
              <span className="eyebrow">Your contact (private until claim accepted)</span>
              <dl className="kv" style={{ marginTop: 12 }}>
                {data.contactEmail && (<><dt>Email</dt><dd>{data.contactEmail}</dd></>)}
                {data.contactPhone && (<><dt>Phone</dt><dd>{data.contactPhone}</dd></>)}
              </dl>
            </section>
          )}

          {/* Accepted claimant: see finder's contact directly here */}
          {!data.isOwner && data.viewerIsAcceptedClaimant && (data.contactEmail || data.contactPhone) && (
            <section className="form-card">
              <span className="eyebrow">Finder's contact</span>
              <p className="muted small" style={{ marginTop: 8 }}>
                Your claim was accepted. Use these details to arrange the handover.
              </p>
              <dl className="kv" style={{ marginTop: 12 }}>
                {data.contactEmail && (<><dt>Email</dt><dd>{data.contactEmail}</dd></>)}
                {data.contactPhone && (<><dt>Phone</dt><dd>{data.contactPhone}</dd></>)}
              </dl>
            </section>
          )}

          {data.isOwner && data.verificationQuestions?.length > 0 && (
            <section className="form-card">
              <span className="eyebrow">Your verification questions (private)</span>
              <ol style={{ paddingLeft: 20, marginTop: 12 }}>
                {data.verificationQuestions.map((q, i) => <li key={i}>{q}</li>)}
              </ol>
            </section>
          )}

          {data.isOwner && r.type === 'FOUND' && data.incomingClaims?.length > 0 && (
            <section className="form-card">
              <span className="eyebrow">Incoming claims</span>
              <p className="small muted" style={{ marginTop: 4 }}>
                Review each claimant's answers below. Accept the one that matches — the rest will be auto-rejected.
              </p>
              <div className="stack" style={{ marginTop: 16 }}>
                {data.incomingClaims.map((c) => (
                  <IncomingClaimCard
                    key={c.id}
                    claim={c}
                    busy={busy}
                    onAccept={() => acceptClaim(c.id)}
                    onReject={(reason) => rejectClaim(c.id, reason)}
                  />
                ))}
              </div>
            </section>
          )}


          {canManage && (r.status === 'ACTIVE' || r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT') && (() => {
            // UC-15: FOUND reports become auction-eligible after 10 days; editing is
            // locked beyond that window (matches backend AUCTION_ELIGIBILITY_DAYS).
            const ageDays = r.createdAt
              ? (Date.now() - new Date(r.createdAt).getTime()) / (1000 * 60 * 60 * 24)
              : 0
            const pastAuctionWindow = r.type === 'FOUND' && ageDays >= 10
            const editLocked = r.status !== 'ACTIVE'
              || (r.type === 'FOUND' && data.incomingClaims?.some((c) => c.status === 'PENDING'))
              || pastAuctionWindow
            const isFound = r.type === 'FOUND'
            const inHandover = isFound && (r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT')
            return (
            <section className="form-card">
              <span className="eyebrow">Manage</span>
              {inHandover && !data.finderConfirmed && (
                <p className="muted small" style={{ marginTop: 8 }}>
                  {data.claimantConfirmed
                    ? 'The claimant confirmed receipt. Mark as handed over to fully resolve this report.'
                    : 'Claim accepted. Once you\'ve handed the item over, mark it below — both parties must confirm to fully resolve.'}
                </p>
              )}
              {inHandover && data.finderConfirmed && !data.claimantConfirmed && (
                <p className="muted small" style={{ marginTop: 8 }}>
                  You marked this as handed over. Waiting for the claimant to confirm receipt.
                </p>
              )}
              {editLocked && r.status === 'ACTIVE' && (
                <p className="muted small" style={{ marginTop: 8 }}>
                  {pastAuctionWindow
                    ? 'Editing is locked — this report is over 10 days old. You can cancel and re-post if you need to change details.'
                    : 'Editing is locked while claims are pending — accept or reject them first.'}
                </p>
              )}
              {(() => {
                const canMarkHandover = inHandover && data.finderConfirmed === false
                const isLostRecover = r.type === 'LOST' && r.status === 'ACTIVE'
                const canCancel = r.status === 'ACTIVE' || r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT'
                return (
              <div className="cluster" style={{ marginTop: 12 }}>
                {!editLocked && (
                  <Link to={`/reports/${r.id}/edit`} className="btn btn--ghost btn--sm">Edit details</Link>
                )}
                {canMarkHandover && (
                  <button
                    className="btn btn--sm" disabled={busy}
                    onClick={async () => {
                      if (!window.confirm('Confirm you\'ve handed the item over? The claimant must also confirm receipt to fully resolve this.')) return
                      try {
                        setBusy(true)
                        await reportsApi.confirmHandover(r.id)
                        await load()
                      } catch (e) {
                        setError(e.response?.data?.message || 'Could not confirm handover.')
                      } finally {
                        setBusy(false)
                      }
                    }}
                  >
                    Mark as handed over
                  </button>
                )}
                {isLostRecover && (
                  <button
                    className="btn btn--sm" disabled={busy}
                    onClick={() => setStatus('RETURNED', 'Confirm you have recovered your item?')}
                  >
                    Mark as recovered
                  </button>
                )}
                {isLostRecover && (
                  <button
                    className="btn btn--ghost btn--sm" disabled={busy}
                    onClick={async () => {
                      if (!window.confirm('Mark this lost report as expired? It will be hidden from the public feed.')) return
                      try {
                        setBusy(true)
                        await reportsApi.expire(r.id)
                        await load()
                      } catch (e) {
                        setError(e.response?.data?.message || 'Could not mark as expired.')
                      } finally {
                        setBusy(false)
                      }
                    }}
                  >
                    Mark as expired
                  </button>
                )}
                {canCancel && (
                  <button
                    className="btn btn--ghost btn--sm" disabled={busy}
                    onClick={() => setStatus(
                      'CANCELLED',
                      r.status === 'CLAIMED' || r.status === 'AWAITING_RECEIPT'
                        ? 'Cancel this report? The accepted claimant will be notified that the handover fell through.'
                        : 'Cancel this report? It will be hidden from the feed.'
                    )}
                  >
                    Cancel report
                  </button>
                )}
              </div>
                )
              })()}
            </section>
            )
          })()}

          {data.isOwner && r.type === 'FOUND' && data.canStartAuction && (
            <StartAuctionSection reportId={r.id} onStarted={load} />
          )}

          {data.auctionId && (
            <section className="form-card">
              <span className="eyebrow">Auction</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                This item {r.status === 'IN_AUCTION' ? 'is currently being auctioned' : 'was put up for auction'}.
              </p>
              <Link to={`/auctions/${data.auctionId}`} className="btn btn--pill btn--sm">View auction</Link>
            </section>
          )}

          {data.isOwner && data.directResponses?.length > 0 && (
            <section className="form-card">
              <span className="eyebrow">Direct responses</span>
              <p className="small muted" style={{ marginTop: 4 }}>
                These students saw your report and posted a found item in response. Open one to claim.
              </p>
              <div className="stack" style={{ marginTop: 16 }}>
                {data.directResponses.map((d) => (
                  <Link key={d.id} to={`/reports/${d.id}`} className="match-row">
                    {d.thumbnailUrl && (
                      <img src={d.thumbnailUrl} alt="" style={{
                        width: 56, height: 56, objectFit: 'cover', marginRight: 'var(--s-3)'
                      }} />
                    )}
                    <div style={{ flex: 1 }}>
                      <p className="match-row__title">{d.title}</p>
                      <p className="small muted">{d.location} · posted by {d.responderName}</p>
                    </div>
                    <span className="badge badge--ink">Open → Claim</span>
                  </Link>
                ))}
              </div>
            </section>
          )}

          {data.isOwner && data.matches?.length > 0 && (
            <section className="form-card">
              <span className="eyebrow">Possible matches</span>
              <p className="small muted" style={{ marginTop: 4 }}>
                Other reports with the same category and overlapping keywords.
              </p>
              <div className="stack" style={{ marginTop: 16 }}>
                {data.matches.map((m) => (
                  <Link key={m.id} to={`/reports/${m.id}`} className="match-row">
                    <div>
                      <p className="match-row__title">{m.title}</p>
                      <p className="small muted">{m.location} · {m.snippet}</p>
                    </div>
                    <span className="badge badge--muted">match {m.score}</span>
                  </Link>
                ))}
              </div>
            </section>
          )}
        </div>
      </main>
    </div>
  )
}

function IncomingClaimCard({ claim, busy, onAccept, onReject }) {
  const [rejectOpen, setRejectOpen] = useState(false)
  const [reason, setReason] = useState('ANSWERS_INCORRECT')
  const pending = claim.status === 'PENDING'

  return (
    <div className="claim-row" style={{
      border: '1px solid var(--color-line-faint)',
      padding: 'var(--s-4)',
    }}>
      <div className="cluster" style={{ justifyContent: 'space-between' }}>
        <div>
          <p style={{ fontWeight: 500 }}>{claim.claimantName}</p>
          <p className="small muted">
            {new Date(claim.createdAt).toLocaleString()}
          </p>
        </div>
        <StatusBadge value={claim.status} />
      </div>

      <ol className="qa-list" style={{ marginTop: 12 }}>
        {claim.qa.map((pair, i) => (
          <li key={i}>
            <p className="qa-list__q">{pair.question}</p>
            <p className="qa-list__a">"{pair.answer}"</p>
          </li>
        ))}
      </ol>

      {pending && (
        <>
          <div className="cluster" style={{ marginTop: 12 }}>
            <button className="btn btn--pill btn--sm" onClick={onAccept} disabled={busy}>
              Accept claim
            </button>
            <button
              className="btn btn--ghost btn--sm"
              onClick={() => setRejectOpen((v) => !v)}
              disabled={busy}
            >
              Reject…
            </button>
          </div>
          {rejectOpen && (
            <div className="stack" style={{ marginTop: 12 }}>
              <div className="field">
                <label>Reason</label>
                <select
                  className="input"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                >
                  {REJECT_REASONS.map((r) => (
                    <option key={r} value={r}>{prettyEnum(r)}</option>
                  ))}
                </select>
              </div>
              <div style={{ display: 'flex', gap: 'var(--s-3)' }}>
                <button className="btn btn--sm" onClick={() => onReject(reason)} disabled={busy}>
                  Confirm rejection
                </button>
                <button className="btn btn--ghost btn--sm" onClick={() => setRejectOpen(false)}>
                  Cancel
                </button>
              </div>
            </div>
          )}
        </>
      )}

      {claim.status === 'ACCEPTED' && claim.claimantEmail && (
        <div style={{ marginTop: 12, padding: 'var(--s-3)', border: '1px solid var(--color-line-faint)', background: '#fafafa' }}>
          <span className="eyebrow" style={{ display: 'block', marginBottom: 6 }}>Claimant contact</span>
          <dl className="kv" style={{ marginTop: 0 }}>
            <dt>Name</dt><dd>{claim.claimantName}</dd>
            <dt>Email</dt><dd><a href={`mailto:${claim.claimantEmail}`}>{claim.claimantEmail}</a></dd>
          </dl>
        </div>
      )}

      {claim.status === 'REJECTED' && claim.rejectionReason && (
        <p className="small muted" style={{ marginTop: 8 }}>
          Rejected: <strong>{prettyEnum(claim.rejectionReason)}</strong>
        </p>
      )}
    </div>
  )
}

function StartAuctionSection({ reportId, onStarted }) {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [startingPrice, setStartingPrice] = useState('140')
  const [minimumBidIncrement, setMinimumBidIncrement] = useState('10')
  const [durationDays, setDurationDays] = useState('3')
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState(null)

  async function start(e) {
    e.preventDefault()
    setBusy(true)
    setErr(null)
    try {
      const a = await auctionsApi.start(reportId, {
        startingPrice: parseFloat(startingPrice),
        minimumBidIncrement: parseFloat(minimumBidIncrement),
        durationDays: parseInt(durationDays, 10),
      })
      onStarted && onStarted()
      navigate(`/auctions/${a.id}`)
    } catch (e) {
      setErr(e.response?.data?.message || 'Could not start auction.')
    } finally { setBusy(false) }
  }

  if (!open) {
    return (
      <section className="form-card">
        <span className="eyebrow">Eligible for auction</span>
        <p className="small muted" style={{ marginTop: 8, marginBottom: 12 }}>
          This report is over 10 days old with no accepted claim. You can put it up for auction —
          students bid, the highest bid wins, and you receive payment via Stripe.
        </p>
        <button className="btn btn--pill btn--sm" onClick={() => setOpen(true)}>
          Start auction
        </button>
      </section>
    )
  }

  return (
    <section className="form-card">
      <span className="eyebrow">Start auction</span>
      <form onSubmit={start} className="stack" style={{ marginTop: 12 }}>
        <div className="field">
          <label htmlFor="startingPrice">Starting price (PKR — min 140, max 100,000)</label>
          <input id="startingPrice" type="number" min="140" max="100000" step="1"
            className="input" required
            value={startingPrice} onChange={(e) => setStartingPrice(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="minimumBidIncrement">Minimum bid increment (PKR)</label>
          <input id="minimumBidIncrement" type="number" min="1" max="10000" step="1"
            className="input" required
            value={minimumBidIncrement} onChange={(e) => setMinimumBidIncrement(e.target.value)} />
          <span className="small muted">Each bid must beat the current by at least this much.</span>
        </div>
        <div className="field">
          <label htmlFor="durationDays">Duration</label>
          <select id="durationDays" className="input" required
            value={durationDays} onChange={(e) => setDurationDays(e.target.value)}>
            <option value="1">1 day</option>
            <option value="3">3 days</option>
            <option value="5">5 days</option>
            <option value="7">7 days</option>
          </select>
        </div>
        <div className="field">
          <label htmlFor="paymentMethod">Payment method supported</label>
          <select id="paymentMethod" className="input" required disabled value="STRIPE" onChange={() => {}}>
            <option value="STRIPE">Stripe</option>
          </select>
          <span className="small muted">Card payments via Stripe. JazzCash support is planned.</span>
        </div>
        {err && <div className="alert">{err}</div>}
        <div style={{ display: 'flex', gap: 'var(--s-3)' }}>
          <button type="submit" className="btn btn--pill btn--sm" disabled={busy}>
            {busy ? 'Starting…' : 'Start auction'}
          </button>
          <button type="button" className="btn btn--ghost btn--sm" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </section>
  )
}
