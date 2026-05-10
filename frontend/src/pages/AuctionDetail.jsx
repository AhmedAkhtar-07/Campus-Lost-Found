import { useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { loadStripe } from '@stripe/stripe-js'
import { Elements, PaymentElement, useStripe, useElements } from '@stripe/react-stripe-js'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import PhotoGallery from '../components/PhotoGallery'
import AdminModerationPanel from '../components/AdminModerationPanel'
import { useAuth } from '../context/AuthContext'
import { auctionsApi, stripeConfigApi } from '../api/auctions'

let stripePromise = null
function getStripe(publishableKey) {
  if (!stripePromise) stripePromise = loadStripe(publishableKey)
  return stripePromise
}

function timeLeft(iso) {
  const ms = new Date(iso).getTime() - Date.now()
  if (ms <= 0) return 'auction over'
  const m = Math.floor(ms / 60000)
  if (m < 60) return `${m} min left`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h}h ${m % 60}m left`
  return `${Math.floor(h / 24)}d ${h % 24}h left`
}

function timeUntil(iso) {
  const ms = new Date(iso).getTime() - Date.now()
  if (ms <= 0) return { expired: true, label: 'EXPIRED' }
  const totalMin = Math.floor(ms / 60000)
  const h = Math.floor(totalMin / 60)
  const m = totalMin % 60
  if (h >= 24) {
    const d = Math.floor(h / 24)
    return { expired: false, label: `${d}d ${h % 24}h ${m}m`, urgent: false }
  }
  return { expired: false, label: `${h}h ${m}m`, urgent: h < 6 }
}

export default function AuctionDetail() {
  const { id } = useParams()
  const { user } = useAuth()
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [bidAmount, setBidAmount] = useState('')
  const [bidError, setBidError] = useState(null)
  const [bidOpen, setBidOpen] = useState(false)
  const [paying, setPaying] = useState(false)
  const [paymentIntent, setPaymentIntent] = useState(null)
  const paymentSectionRef = useRef(null)

  useEffect(() => { load() }, [id])

  useEffect(() => {
    if (paying && paymentSectionRef.current) {
      paymentSectionRef.current.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
  }, [paying])
  // Tick every 30s for the countdown
  useEffect(() => {
    const t = setInterval(() => setData((d) => d ? { ...d } : d), 30000)
    return () => clearInterval(t)
  }, [])
  // Prefill the bid input with the current minimum whenever the auction reloads.
  useEffect(() => {
    if (!data) return
    const min = data.currentBid
      ? Number(data.currentBid) + Number(data.minimumBidIncrement || 1)
      : Number(data.startingPrice)
    setBidAmount(String(min))
  }, [data?.currentBid, data?.startingPrice, data?.minimumBidIncrement])

  async function load() {
    setLoading(true)
    setError(null)
    try { setData(await auctionsApi.get(id)) }
    catch (e) {
      const msg = e.response?.status === 404
        ? 'This auction is no longer available — it may have been removed by an admin.'
        : (e.response?.data?.message || 'Failed to load auction.')
      setError(msg)
    }
    finally { setLoading(false) }
  }

  async function placeBid(e) {
    e.preventDefault()
    setBidError(null)
    const amt = parseFloat(bidAmount)
    if (!bidAmount.trim() || Number.isNaN(amt)) {
      setBidError('Enter a number.')
      return
    }
    // Frontend pre-check matches backend rule: first bid must be exactly start OR ≥ start+inc.
    const start = Number(data.startingPrice)
    const inc = Number(data.minimumBidIncrement || 1)
    if (data.currentBid == null) {
      if (amt !== start && amt < start + inc) {
        setBidError(`First bid must be exactly PKR ${start} (the starting price) or at least PKR ${start + inc} (start + minimum increment).`)
        return
      }
    } else {
      const minNext = Number(data.currentBid) + inc
      if (amt < minNext) {
        setBidError(`Your bid must be at least PKR ${minNext} (current PKR ${data.currentBid} + increment PKR ${inc}).`)
        return
      }
    }
    setBusy(true)
    try {
      await auctionsApi.bid(id, amt)
      setBidAmount('')
      await load()
    } catch (err) {
      setBidError(err.response?.data?.message || 'Could not place bid.')
    } finally { setBusy(false) }
  }

  async function startPayment() {
    setBusy(true)
    setError(null)
    try {
      const intent = await auctionsApi.createPaymentIntent(id)
      setPaymentIntent(intent)
      setPaying(true)
    } catch (err) {
      setError(err.response?.data?.message || 'Could not start payment.')
    } finally { setBusy(false) }
  }

  async function onPaymentSuccess() {
    setPaying(false)
    setPaymentIntent(null)
    await auctionsApi.confirmPayment(id)
    await load()
  }

  async function confirmHandover() {
    if (!window.confirm('Confirm you completed the handover?')) return
    setBusy(true)
    try { await auctionsApi.confirmCompletion(id); await load() }
    catch (err) { setError(err.response?.data?.message || 'Could not confirm.') }
    finally { setBusy(false) }
  }

  async function cancelAuction() {
    if (!window.confirm('Cancel this auction? It will return to ACTIVE status.')) return
    setBusy(true)
    try { await auctionsApi.cancel(id); await load() }
    catch (err) { setError(err.response?.data?.message || 'Could not cancel.') }
    finally { setBusy(false) }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  if (!data) return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>

  const a = data
  const minBid = a.currentBid
    ? Number(a.currentBid) + Number(a.minimumBidIncrement || 1)
    : Number(a.startingPrice)

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/auctions" className="back-link">← Back to auctions</Link>

          <AdminModerationPanel kind="auction" id={a.id}
            ownerId={a.finderId}
            ownerName={a.finderName} ownerEmail={null}
            status={a.status}
            activeRecordsLabel={
              a.bids?.length > 0
                ? `${a.bids.length} bid(s) placed`
                : (a.status === 'LIVE' ? 'Auction is live' : null)
            } />

          {a.status === 'ENDED' && a.isWinner && a.paymentDeadline && (() => {
            const t = timeUntil(a.paymentDeadline)
            return (
              <div className="payment-deadline-banner" style={{
                border: '3px solid var(--color-ink)',
                padding: 'var(--s-4)',
                background: '#fff',
                color: 'var(--color-ink)',
                boxShadow: '6px 6px 0 var(--color-ink)',
              }}>
                <div className="cluster" style={{ justifyContent: 'space-between', flexWrap: 'wrap', gap: 'var(--s-3)' }}>
                  <div>
                    <p style={{ fontSize: 'var(--fs-sm)', textTransform: 'uppercase', letterSpacing: '0.1em', marginBottom: 4 }}>
                      You won — payment due
                    </p>
                    <p style={{ fontSize: 'var(--fs-xl)', fontWeight: 600, lineHeight: 1.1 }}>
                      {t.label}
                    </p>
                    <p className="small muted" style={{ marginTop: 4 }}>
                      Deadline: {new Date(a.paymentDeadline).toLocaleString()}
                    </p>
                  </div>
                  <button className="btn btn--pill" disabled={busy || paying} onClick={startPayment}>
                    Pay Now
                  </button>
                </div>
              </div>
            )
          })()}

          <div className="stack-sm">
            <div className="cluster">
              <StatusBadge value={a.status} kind="auction" />
              {a.status === 'LIVE' && (
                <span className="badge badge--muted">{timeLeft(a.endsAt)}</span>
              )}
            </div>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>{a.reportTitle}</h1>
            <p className="muted">By <strong>{a.finderName}</strong> · started {new Date(a.startsAt).toLocaleString()}</p>
          </div>

          {error && <div className="alert">{error}</div>}

          {a.reportPhotoUrls?.length > 0 && (
            <section className="form-card" style={{ padding: 0, overflow: 'hidden' }}>
              <PhotoGallery urls={a.reportPhotoUrls} />
            </section>
          )}

          <section className="form-card">
            <p style={{ whiteSpace: 'pre-wrap' }}>{a.reportDescription}</p>
          </section>

          <section className="form-card">
            <span className="eyebrow">Auction status</span>
            <dl className="kv" style={{ marginTop: 12 }}>
              <dt>Starting price</dt><dd>PKR {a.startingPrice}</dd>
              <dt>Minimum bid increment</dt><dd>PKR {a.minimumBidIncrement}</dd>
              <dt>{a.status === 'LIVE' ? 'Current bid' : 'Final price'}</dt>
              <dd>
                {a.status === 'LIVE'
                  ? (a.currentBid ? `PKR ${a.currentBid} (by ${a.currentBidderName})` : 'No bids yet')
                  : (a.finalPrice ? `PKR ${a.finalPrice} — winner: ${a.winnerName}` : 'No bids')}
              </dd>
              <dt>Ends</dt><dd>{new Date(a.endsAt).toLocaleString()}</dd>
              {a.paymentDeadline && a.status === 'ENDED' && (
                <>
                  <dt>Payment deadline</dt>
                  <dd>{new Date(a.paymentDeadline).toLocaleString()}</dd>
                </>
              )}
            </dl>
          </section>

          {/* Bidding (LIVE, non-finder) — UC-16: button first, form expands on click. */}
          {a.status === 'LIVE' && !a.isFinder && user?.role === 'STUDENT' && (
            <section className="form-card">
              <span className="eyebrow">Place a bid</span>
              {!bidOpen ? (
                <>
                  <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                    {a.currentBid == null
                      ? `No bids yet. Starting price PKR ${a.startingPrice} · minimum increment PKR ${a.minimumBidIncrement}.`
                      : `Current bid PKR ${a.currentBid}${a.currentBidderName ? ` (by ${a.currentBidderName})` : ''}. Next bid must be at least PKR ${minBid}.`}
                  </p>
                  <button className="btn btn--pill btn--sm" onClick={() => setBidOpen(true)}>
                    Place Bid — PKR {minBid}
                  </button>
                  {a.isCurrentHighBidder && (
                    <p className="small muted" style={{ marginTop: 8 }}>You're the current high bidder.</p>
                  )}
                </>
              ) : (
                <form onSubmit={placeBid} className="stack" style={{ marginTop: 12 }}>
                  <div className="field">
                    <label htmlFor="bid">
                      {a.currentBid == null
                        ? `Your bid (PKR) — exactly PKR ${a.startingPrice} or at least PKR ${Number(a.startingPrice) + Number(a.minimumBidIncrement || 1)}`
                        : `Your bid (PKR) — minimum PKR ${minBid}`}
                    </label>
                    <input id="bid" type="number" min={a.startingPrice} step="1"
                      className="input" required
                      value={bidAmount}
                      onChange={(e) => { setBidAmount(e.target.value); setBidError(null) }}
                      placeholder={String(minBid)} />
                  </div>
                  {bidError && (
                    <div className="alert" role="alert">{bidError}</div>
                  )}
                  <div className="cluster">
                    <button type="submit" className="btn btn--pill btn--sm" disabled={busy}>
                      {busy ? 'Placing…' : `Place Bid — PKR ${bidAmount || minBid}`}
                    </button>
                    <button type="button" className="btn btn--ghost btn--sm" disabled={busy}
                      onClick={() => { setBidOpen(false); setBidError(null) }}>
                      Cancel
                    </button>
                  </div>
                </form>
              )}
            </section>
          )}

          {/* Bid history */}
          {a.bids?.length > 0 && (
            <section className="form-card">
              <span className="eyebrow">Bid history</span>
              <ol className="stack" style={{ marginTop: 12, paddingLeft: 0, listStyle: 'none' }}>
                {a.bids.map((b, i) => (
                  <li key={i} className="cluster" style={{ justifyContent: 'space-between' }}>
                    <span>{b.bidderName} · PKR {b.amount}</span>
                    <span className="small muted">{new Date(b.placedAt).toLocaleString()}</span>
                  </li>
                ))}
              </ol>
            </section>
          )}

          {paying && paymentIntent && (
            <section className="form-card" ref={paymentSectionRef}>
              <span className="eyebrow">Payment</span>
              <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                Charging USD {paymentIntent.amountUsd} (≈ PKR {paymentIntent.amountPkr}).
              </p>
              <Elements stripe={getStripe(paymentIntent.publishableKey)}
                options={{ clientSecret: paymentIntent.clientSecret }}>
                <CheckoutForm onSuccess={onPaymentSuccess}
                  onCancel={() => { setPaying(false); setPaymentIntent(null) }}
                  onError={(msg) => setError(msg)} />
              </Elements>
            </section>
          )}

          {/* Payment receipt */}
          {a.payment && a.payment.status === 'COMPLETED' && (
            <section className="form-card">
              <span className="eyebrow">Payment receipt</span>
              <dl className="kv" style={{ marginTop: 12 }}>
                <dt>Reference</dt><dd>{a.payment.transactionRef}</dd>
                <dt>Amount</dt><dd>PKR {a.payment.amountPkr} (USD {a.payment.amountUsd})</dd>
                <dt>Method</dt><dd>{a.payment.method}</dd>
                <dt>Status</dt><dd>{a.payment.status === 'COMPLETED' ? 'PAID' : a.payment.status}</dd>
                <dt>Stripe ID</dt><dd><code style={{ fontSize: '0.85em' }}>{a.payment.stripePaymentIntentId}</code></dd>
                <dt>Paid at</dt><dd>{new Date(a.payment.completedAt).toLocaleString()}</dd>
                {/* Hidden duplicate to avoid an empty line — Status above is shown as PAID. */}
              </dl>
            </section>
          )}

          {/* Contact details — revealed once the auction ends so finder + winner can coordinate a handover */}
          {(a.status === 'ENDED' || a.status === 'PAID' || a.status === 'COMPLETED') && a.contacts && (
            <section className="form-card">
              <span className="eyebrow">Contact details</span>
              <p className="muted small" style={{ marginTop: 4, marginBottom: 16 }}>
                Use these to coordinate the handover.
              </p>
              <dl className="kv">
                <dt>{a.isFinder ? 'Winner' : 'Finder'}</dt>
                <dd>{a.isFinder ? a.winnerName : a.finderName}</dd>
                <dt>Email</dt>
                <dd>{a.isFinder ? a.contacts.winnerEmail : a.contacts.finderEmail}</dd>
                {!a.isFinder && a.contacts.finderPhone && (
                  <><dt>Phone</dt><dd>{a.contacts.finderPhone}</dd></>
                )}
              </dl>
            </section>
          )}

          {/* Handover confirmation — viewer-aware copy mirrors barter UX. */}
          {(a.status === 'PAID' || a.status === 'COMPLETED') && (a.isFinder || a.isWinner) && (() => {
            const finderDone = !!a.finderConfirmedAt
            const winnerDone = !!a.winnerConfirmedAt
            let waitingMsg = null
            if (a.status === 'PAID') {
              if (a.isFinder) {
                if (!finderDone && winnerDone) waitingMsg = 'The winner has confirmed receipt. Waiting for your confirmation'
                else if (finderDone && !winnerDone) waitingMsg = 'You confirmed handover. Waiting for the winner to confirm receipt'
              } else if (a.isWinner) {
                if (!winnerDone && finderDone) waitingMsg = 'The finder has confirmed handover. Waiting for your confirmation'
                else if (winnerDone && !finderDone) waitingMsg = 'You confirmed receipt. Waiting for the finder to confirm handover'
              }
            }
            return (
              <section className="form-card">
                <span className="eyebrow">
                  {a.status === 'COMPLETED' ? 'Auction completed' : 'Confirm handover'}
                </span>
                <p className="muted small" style={{ marginTop: 8, marginBottom: 12 }}>
                  {a.status === 'COMPLETED'
                    ? 'Both parties confirmed the exchange.'
                    : waitingMsg
                      ? waitingMsg + '.'
                      : 'Once you and the other party meet up and exchange the item, both must confirm here.'}
                </p>
                <div className="cluster">
                  <span className="small muted">
                    Finder: <strong>{finderDone ? 'Confirmed' : 'Not Confirmed'}</strong> ·
                    Winner: <strong>{winnerDone ? 'Confirmed' : 'Not Confirmed'}</strong>
                  </span>
                </div>
                {a.status === 'PAID' && a.isFinder && !finderDone && (
                  <button className="btn btn--pill btn--sm" style={{ marginTop: 12 }}
                    disabled={busy} onClick={confirmHandover}>
                    Mark as Sold / Handed Over
                  </button>
                )}
                {a.status === 'PAID' && a.isWinner && !winnerDone && (
                  <button className="btn btn--pill btn--sm" style={{ marginTop: 12 }}
                    disabled={busy} onClick={confirmHandover}>
                    Confirm Received
                  </button>
                )}
              </section>
            )
          })()}

          {/* Finder cancel — only if no bids have been placed */}
          {a.isFinder && (a.status === 'LIVE' || a.status === 'ENDED')
            && (!a.bids || a.bids.length === 0) && (
            <section className="form-card">
              <span className="eyebrow">Manage auction</span>
              <p className="small muted" style={{ marginTop: 8 }}>
                No bids yet — you can cancel and relist if needed.
              </p>
              <button className="btn btn--ghost btn--sm" style={{ marginTop: 12 }}
                disabled={busy} onClick={cancelAuction}>
                Cancel auction
              </button>
            </section>
          )}
        </div>
      </main>
    </div>
  )
}

function CheckoutForm({ onSuccess, onCancel, onError }) {
  const stripe = useStripe()
  const elements = useElements()
  const [submitting, setSubmitting] = useState(false)

  async function submit(e) {
    e.preventDefault()
    if (!stripe || !elements) return
    setSubmitting(true)
    const { error: stripeError } = await stripe.confirmPayment({
      elements,
      confirmParams: { return_url: window.location.href },
      redirect: 'if_required',
    })
    setSubmitting(false)
    if (stripeError) {
      onError(stripeError.message || 'Payment failed.')
      return
    }
    onSuccess()
  }

  return (
    <form onSubmit={submit} className="stack" style={{ marginTop: 12 }}>
      <PaymentElement options={{ wallets: { applePay: 'never', googlePay: 'never', link: 'never' } }} />
      <div style={{ display: 'flex', gap: 'var(--s-3)' }}>
        <button type="submit" className="btn btn--pill btn--sm" disabled={!stripe || submitting}>
          {submitting ? 'Processing…' : 'Pay now'}
        </button>
        <button type="button" className="btn btn--ghost btn--sm" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  )
}
