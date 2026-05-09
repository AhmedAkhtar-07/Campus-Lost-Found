import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import PhotoGallery from '../components/PhotoGallery'
import PhotoPicker from '../components/PhotoPicker'
import AdminModerationPanel from '../components/AdminModerationPanel'
import { useAuth } from '../context/AuthContext'
import { barterApi, BARTER_REJECT_REASONS } from '../api/barter'
import { ITEM_CATEGORIES, prettyEnum } from '../api/reports'

// Per-side waiting message — viewer-aware so the banner asks the right person to act.
//   viewerSide: 'owner' | 'offerer' | null  (null = viewer is neither party, e.g. admin)
function listingBanner(l, accepted, viewerSide) {
  if (l.status === 'AGREED') {
    const ownerDone = !!accepted?.ownerConfirmedAt
    const offererDone = !!accepted?.offererConfirmedAt
    if (ownerDone && offererDone) {
      // Edge: data still says AGREED but both confirmed — server flips to COMPLETED
      // on the next mutation. Fall through to the generic message in the meantime.
      return `Trade agreed — both parties need to confirm completion below.`
    }
    if (viewerSide === 'owner') {
      if (!ownerDone) return `The other party has confirmed. Waiting for your confirmation.`
      if (!offererDone) return `You confirmed. Waiting for the other party's confirmation.`
    }
    if (viewerSide === 'offerer') {
      if (!offererDone) return `The other party has confirmed. Waiting for your confirmation.`
      if (!ownerDone) return `You confirmed. Waiting for the other party's confirmation.`
    }
    // Viewer is neither party (admin, etc.) — show neutral progress.
    if (ownerDone || offererDone) return `One party has confirmed; waiting for the other.`
    return `Trade agreed — both parties need to confirm completion below.`
  }
  if (l.status === 'COMPLETED') return `Trade already completed. No further action is possible on this listing.`
  if (l.status === 'CANCELLED') return `This listing was cancelled.`
  return null
}

export default function BarterDetail() {
  const { id } = useParams()
  const navigate = useNavigate()
  const { user } = useAuth()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => { load() }, [id])

  async function load() {
    setLoading(true)
    setError(null)
    try { setData(await barterApi.get(id)) }
    catch (e) {
      const msg = e.response?.status === 404
        ? 'This barter listing is no longer available — it may have been removed by its owner or by an admin.'
        : (e.response?.data?.message || 'Failed to load.')
      setError(msg)
    }
    finally { setLoading(false) }
  }

  async function submitOffer(body, photos) {
    setBusy(true)
    try {
      const created = await barterApi.submitOffer(id, body)
      if (photos?.length) {
        try { await barterApi.uploadOfferPhotos(created.id, photos) } catch {/* soft */}
      }
      await load()
    } catch (e) { setError(e.response?.data?.message || 'Could not submit offer.') }
    finally { setBusy(false) }
  }

  async function acceptOffer(offerId) {
    if (!window.confirm('Accept this offer? Other pending offers will be auto-rejected.')) return
    setBusy(true)
    try { await barterApi.acceptOffer(offerId); await load() }
    catch (e) { setError(e.response?.data?.message || 'Could not accept offer.') }
    finally { setBusy(false) }
  }

  async function rejectOffer(offerId, reason) {
    setBusy(true)
    try { await barterApi.rejectOffer(offerId, reason); await load() }
    catch (e) { setError(e.response?.data?.message || 'Could not reject offer.') }
    finally { setBusy(false) }
  }

  async function confirmTrade(offerId) {
    if (!window.confirm('Confirm you completed this trade? Once both parties confirm, the listing closes as Completed.')) return
    setBusy(true)
    try { await barterApi.confirmTrade(offerId); await load() }
    catch (e) { setError(e.response?.data?.message || 'Could not confirm.') }
    finally { setBusy(false) }
  }

  async function cancelListing() {
    if (!window.confirm('Cancel this listing? Pending offers will be auto-rejected.')) return
    setBusy(true)
    try { await barterApi.cancel(id); await load() }
    catch (e) { setError(e.response?.data?.message || 'Could not cancel.') }
    finally { setBusy(false) }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  if (!data) return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>

  const l = data.listing
  const isStudent = user?.role === 'STUDENT'
  const accepted = data.acceptedOffer
  const viewerOfferStatus = l.viewerOfferStatus || null
  const canOffer = !l.isOwner && isStudent && l.status === 'ACTIVE' && viewerOfferStatus === null
  const isAcceptedOfferer = accepted && user && accepted.offerId && !l.isOwner && viewerOfferStatus === 'ACCEPTED'
  // Which side the viewer is on (drives the per-side waiting copy).
  const viewerSide = l.isOwner ? 'owner' : (isAcceptedOfferer ? 'offerer' : null)

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/barter" className="back-link">← Back to barter market</Link>

          <div className="stack-sm">
            <div className="cluster">
              <StatusBadge value={l.status} kind="barter" />{/* AGREED → "Accepted" */}
              <span className="badge badge--muted">{prettyEnum(l.category)}</span>
            </div>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>{l.title}</h1>
            <p className="muted">
              Posted by <strong>{l.ownerName}</strong> · {new Date(l.createdAt).toLocaleString()}
            </p>
          </div>

          {error && <div className="alert">{error}</div>}

          <AdminModerationPanel kind="barter" id={l.id}
            ownerId={l.ownerId}
            ownerName={l.ownerName} ownerEmail={l.contactEmail}
            status={l.status}
            activeRecordsLabel={
              data.incomingOffers?.filter((o) => o.status === 'PENDING' || o.status === 'ACCEPTED').length > 0
                ? `${data.incomingOffers.filter((o) => o.status === 'PENDING' || o.status === 'ACCEPTED').length} pending/accepted offer(s)`
                : (l.status === 'AGREED' ? 'Trade agreed — handover in progress' : null)
            } />

          {listingBanner(l, accepted, viewerSide) && (
            <div className="alert alert--outline" role="status">{listingBanner(l, accepted, viewerSide)}</div>
          )}

          {l.photoUrls?.length > 0 && (
            <section className="form-card" style={{ padding: 0, overflow: 'hidden' }}>
              <PhotoGallery urls={l.photoUrls} />
            </section>
          )}

          <section className="form-card">
            <span className="eyebrow">Listing details</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Category</dt><dd>{prettyEnum(l.category)}</dd>
              {l.itemCondition && (<><dt>Condition</dt><dd>{l.itemCondition}</dd></>)}
              {l.location && (<><dt>Location</dt><dd>{l.location}</dd></>)}
              <dt>Contact via</dt><dd>{prettyEnum(l.contactPreference)}</dd>
            </dl>
            <hr className="divider divider--faint" />
            <span className="eyebrow">Description</span>
            <p style={{ whiteSpace: 'pre-wrap', marginTop: 12 }}>{l.description}</p>
          </section>

          <section className="form-card">
            <span className="eyebrow">Wants in exchange</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Category</dt><dd>{prettyEnum(l.wantsCategory)}</dd>
            </dl>
            <p style={{ whiteSpace: 'pre-wrap', marginTop: 12 }}>{l.wantsDescription}</p>
          </section>

          {/* Viewer's offer status cards */}
          {!l.isOwner && isStudent && viewerOfferStatus === 'PENDING' && (
            <section className="form-card">
              <span className="eyebrow">Your offer is pending</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                The owner will review your offer. Track outcomes in My barter.
              </p>
              <Link to="/me/barter" className="btn btn--ghost btn--sm">View my offers</Link>
            </section>
          )}
          {!l.isOwner && isStudent && viewerOfferStatus === 'REJECTED' && (
            <section className="form-card">
              <span className="eyebrow">Your offer was rejected</span>
              <p className="muted small" style={{ marginTop: 8 }}>
                You can't submit another offer on this listing.
              </p>
            </section>
          )}
          {!l.isOwner && isStudent && viewerOfferStatus === 'WITHDRAWN' && (
            <section className="form-card">
              <span className="eyebrow">You withdrew your offer</span>
            </section>
          )}

          {/* Offer submit form */}
          {canOffer && (
            <BarterOfferForm busy={busy} onSubmit={submitOffer} />
          )}

          {/* Owner: contact (private) */}
          {l.isOwner && (l.contactEmail || l.contactPhone) && (
            <section className="form-card">
              <span className="eyebrow">Your contact (shared once you accept an offer)</span>
              <dl className="kv" style={{ marginTop: 12 }}>
                {l.contactEmail && <><dt>Email</dt><dd>{l.contactEmail}</dd></>}
                {l.contactPhone && <><dt>Phone</dt><dd>{l.contactPhone}</dd></>}
              </dl>
            </section>
          )}

          {/* Incoming offers (owner, only for ACTIVE listings; once AGREED, accepted offer block below shows it) */}
          {l.isOwner && l.status === 'ACTIVE' && (
            <section className="form-card">
              <span className="eyebrow">Incoming offers</span>
              {data.incomingOffers?.length > 0 ? (
                <>
                  <p className="small muted" style={{ marginTop: 4 }}>
                    Accept the one you like — others will be auto-rejected.
                  </p>
                  <div className="stack" style={{ marginTop: 16 }}>
                    {data.incomingOffers.map((o) => (
                      <IncomingOfferCard
                        key={o.id} offer={o} busy={busy}
                        onAccept={() => acceptOffer(o.id)}
                        onReject={(reason) => rejectOffer(o.id, reason)}
                      />
                    ))}
                  </div>
                </>
              ) : (
                <p className="small muted" style={{ marginTop: 8 }}>
                  No trade requests received yet. Once someone proposes a trade, you'll see it here.
                </p>
              )}
            </section>
          )}

          {/* AGREED: accepted offer + confirm flow */}
          {accepted && (l.status === 'AGREED' || l.status === 'COMPLETED') && (() => {
            const ownerDone = !!accepted.ownerConfirmedAt
            const offererDone = !!accepted.offererConfirmedAt
            // Per-side waiting copy — the viewer needs to know whether THEY still
            // need to act, or whether they're waiting on the other party.
            let waitingMsg = null
            if (l.status === 'AGREED') {
              if (viewerSide === 'owner') {
                if (!ownerDone && offererDone) waitingMsg = 'The other party has confirmed. Waiting for your confirmation'
                else if (ownerDone && !offererDone) waitingMsg = 'You confirmed. Waiting for the other party’s confirmation'
              } else if (viewerSide === 'offerer') {
                if (!offererDone && ownerDone) waitingMsg = 'The other party has confirmed. Waiting for your confirmation'
                else if (offererDone && !ownerDone) waitingMsg = 'You confirmed. Waiting for the other party’s confirmation'
              } else if (ownerDone || offererDone) {
                waitingMsg = 'One party has confirmed; waiting for the other'
              }
            }
            return (
            <section className="form-card">
              <span className="eyebrow">
                {l.status === 'COMPLETED' ? 'Trade completed' : 'Trade in progress'}
              </span>
              <p className="muted small" style={{ marginTop: 4, marginBottom: 12 }}>
                {l.status === 'COMPLETED'
                  ? 'Both parties confirmed the exchange.'
                  : waitingMsg
                    ? waitingMsg + '.'
                    : 'Use the contact details below to meet up. Each side confirms once the items have been exchanged.'}
              </p>
              <dl className="kv">
                <dt>Other party</dt>
                <dd>{l.isOwner ? accepted.offererName : l.ownerName}</dd>
                <dt>Their email</dt>
                <dd>{l.isOwner ? accepted.offererEmail : accepted.ownerEmail}</dd>
                {!l.isOwner && accepted.ownerPhone && (
                  <><dt>Their phone</dt><dd>{accepted.ownerPhone}</dd></>
                )}
              </dl>
              <div className="cluster" style={{ marginTop: 16 }}>
                <span className="small muted">
                  Owner: <strong>{ownerDone ? 'Confirmed' : 'Not Confirmed'}</strong> ·
                  Offerer: <strong>{offererDone ? 'Confirmed' : 'Not Confirmed'}</strong>
                </span>
              </div>
              {l.status === 'AGREED' &&
                ((l.isOwner && !accepted.ownerConfirmedAt) ||
                 (!l.isOwner && isAcceptedOfferer && !accepted.offererConfirmedAt)) && (
                <div style={{ marginTop: 12 }}>
                  <button
                    className="btn btn--pill btn--sm" disabled={busy}
                    onClick={() => confirmTrade(accepted.offerId)}
                  >
                    Confirm I completed the trade
                  </button>
                </div>
              )}
            </section>
            )
          })()}

          {/* Owner manage */}
          {l.isOwner && (l.status === 'ACTIVE' || l.status === 'AGREED') && (() => {
            const editLocked = l.status === 'ACTIVE'
              && data.incomingOffers?.some((o) => o.status === 'PENDING')
            return (
            <section className="form-card">
              <span className="eyebrow">Manage listing</span>
              {editLocked && (
                <p className="muted small" style={{ marginTop: 8 }}>
                  Editing is locked while offers are pending — accept or reject them first.
                </p>
              )}
              <div className="cluster" style={{ marginTop: 12 }}>
                {l.status === 'ACTIVE' && !editLocked && (
                  <Link to={`/barter/${l.id}/edit`} className="btn btn--ghost btn--sm">Edit details</Link>
                )}
                <button className="btn btn--ghost btn--sm" disabled={busy} onClick={cancelListing}>
                  Cancel listing
                </button>
              </div>
            </section>
            )
          })()}
        </div>
      </main>
    </div>
  )
}

function BarterOfferForm({ busy, onSubmit }) {
  const [open, setOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [category, setCategory] = useState('OTHER')
  const [description, setDescription] = useState('')
  const [photos, setPhotos] = useState([])
  const photoMissing = photos.length === 0

  function submit(e) {
    e.preventDefault()
    if (!title.trim() || !description.trim() || photoMissing) return
    onSubmit(
      { offerTitle: title.trim(), offerCategory: category, offerDescription: description.trim() },
      photos
    )
  }

  if (!open) {
    return (
      <section className="form-card">
        <span className="eyebrow">Interested?</span>
        <h2 style={{ fontSize: 'var(--fs-md)', marginTop: 8, marginBottom: 8 }}>
          Submit a trade <span className="italic-fancy">request</span>
        </h2>
        <p className="muted small" style={{ marginBottom: 16 }}>
          Describe what you'd offer in exchange. If accepted, you'll both receive each other's contact details.
        </p>
        <button className="btn btn--pill btn--sm" onClick={() => setOpen(true)}>
          Submit Trade Request
        </button>
      </section>
    )
  }

  return (
    <section className="form-card">
      <span className="eyebrow">Your trade request</span>
      <form onSubmit={submit} className="stack" style={{ marginTop: 12 }}>
        <div className="field">
          <label htmlFor="offerTitle">Item you're offering</label>
          <input id="offerTitle" className="input" required maxLength={200}
            value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="offerCategory">Category</label>
          <select id="offerCategory" className="input" required
            value={category} onChange={(e) => setCategory(e.target.value)}>
            {ITEM_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="offerDesc">Description</label>
          <textarea id="offerDesc" className="input" required rows={4} maxLength={4000}
            value={description} onChange={(e) => setDescription(e.target.value)} />
        </div>
        <div className="form-grid__full">
          <span className="eyebrow" style={{ display: 'block', marginBottom: 8 }}>
            Photos <span className="req">* required · at least 1</span>
          </span>
          <p className="small muted" style={{ marginBottom: 10 }}>
            Show what you're offering — the listing owner needs to see the item.
          </p>
          <div className={photoMissing ? 'photo-picker--required' : ''}>
            <PhotoPicker files={photos} onChange={setPhotos} />
          </div>
        </div>
        <div style={{ display: 'flex', gap: 'var(--s-3)', alignItems: 'center' }}>
          {photoMissing && (
            <span className="small muted" style={{ marginRight: 'auto' }}>
              Add at least one photo to submit.
            </span>
          )}
          <button type="submit" className="btn btn--pill btn--sm" disabled={busy || photoMissing}>
            {busy ? 'Submitting…' : 'Submit Trade Request'}
          </button>
          <button type="button" className="btn btn--ghost btn--sm" onClick={() => setOpen(false)}>Cancel</button>
        </div>
      </form>
    </section>
  )
}

function IncomingOfferCard({ offer, busy, onAccept, onReject }) {
  const [rejectOpen, setRejectOpen] = useState(false)
  const [reason, setReason] = useState('NOT_INTERESTED')
  const pending = offer.status === 'PENDING'

  return (
    <div className="claim-row" style={{ border: '1px solid var(--color-line-faint)', padding: 'var(--s-4)' }}>
      <div className="cluster" style={{ justifyContent: 'space-between' }}>
        <div>
          <p style={{ fontWeight: 500 }}>{offer.offererName}</p>
          <p className="small muted">{new Date(offer.createdAt).toLocaleString()}</p>
        </div>
        <StatusBadge value={offer.status} />
      </div>
      <dl className="kv" style={{ marginTop: 12 }}>
        <dt>Offering</dt><dd>{offer.offerTitle}</dd>
        <dt>Category</dt><dd>{prettyEnum(offer.offerCategory)}</dd>
      </dl>
      <p style={{ whiteSpace: 'pre-wrap', marginTop: 8 }}>{offer.offerDescription}</p>
      {offer.offerPhotoUrls?.length > 0 && (
        <div style={{ marginTop: 12 }}>
          <PhotoGallery urls={offer.offerPhotoUrls} />
        </div>
      )}
      {pending && (
        <>
          <div className="cluster" style={{ marginTop: 12 }}>
            <button className="btn btn--pill btn--sm" onClick={onAccept} disabled={busy}>Accept offer</button>
            <button className="btn btn--ghost btn--sm" onClick={() => setRejectOpen((v) => !v)} disabled={busy}>Reject…</button>
          </div>
          {rejectOpen && (
            <div className="stack" style={{ marginTop: 12 }}>
              <div className="field">
                <label>Reason</label>
                <select className="input" value={reason} onChange={(e) => setReason(e.target.value)}>
                  {BARTER_REJECT_REASONS.map((r) => <option key={r} value={r}>{prettyEnum(r)}</option>)}
                </select>
              </div>
              <div style={{ display: 'flex', gap: 'var(--s-3)' }}>
                <button className="btn btn--sm" onClick={() => onReject(reason)} disabled={busy}>Confirm rejection</button>
                <button className="btn btn--ghost btn--sm" onClick={() => setRejectOpen(false)}>Cancel</button>
              </div>
            </div>
          )}
        </>
      )}
      {offer.status === 'REJECTED' && offer.rejectionReason && (
        <p className="small muted" style={{ marginTop: 8 }}>
          Rejected: <strong>{prettyEnum(offer.rejectionReason)}</strong>
        </p>
      )}
    </div>
  )
}
