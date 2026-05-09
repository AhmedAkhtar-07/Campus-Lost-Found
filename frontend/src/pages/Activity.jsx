import { useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import TopNav from '../components/TopNav'
import { activityApi, ACTIVITY_LABELS } from '../api/activity'

function formatTime(iso) {
  return new Date(iso).toLocaleString(undefined, {
    month: 'short', day: 'numeric',
    hour: '2-digit', minute: '2-digit',
  })
}

const TABS = [
  { id: 'lostfound', label: 'Lost & Found' },
  { id: 'barter',    label: 'Bartering' },
  { id: 'auctions',  label: 'Auctions' },
]

export default function Activity() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [tab, setTab] = useState('lostfound')

  useEffect(() => { load() }, [])

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setItems(await activityApi.feed())
    } catch (e) {
      setError(e.response?.data?.message || 'Failed to load activity.')
    } finally {
      setLoading(false)
    }
  }

  // Pre-bucket items into spec-mandated subsections per tab.
  const buckets = useMemo(() => bucketize(items), [items])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/" className="back-link">← Back to home</Link>

          <div className="stack-sm">
            <span className="eyebrow">My activity</span>
            <h1 className="display">
              Your <span className="italic-fancy">timeline</span>
            </h1>
            <p className="muted">
              Everything you've done — organised by Lost &amp; Found, Bartering, and Auctions.
            </p>
          </div>

          <div className="chip-group">
            {TABS.map((t) => (
              <button
                key={t.id}
                onClick={() => setTab(t.id)}
                className={`chip ${tab === t.id ? 'chip--active' : ''}`}
              >
                {t.label}
              </button>
            ))}
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="italic-fancy muted">Loading…</p>
          ) : items.length === 0 ? (
            <section className="form-card">
              <p className="muted">
                No activity yet. Once you post a report, submit a claim, or place a bid, it'll show up here.
              </p>
            </section>
          ) : tab === 'lostfound' ? (
            <LostFoundTab buckets={buckets.lostfound} />
          ) : tab === 'barter' ? (
            <BarterTab buckets={buckets.barter} />
          ) : (
            <AuctionsTab buckets={buckets.auctions} />
          )}
        </div>
      </main>
    </div>
  )
}

// ============================================================================
// Sub-section components
// ============================================================================

function LostFoundTab({ buckets }) {
  const total = buckets.lost.length + buckets.found.length
    + buckets.claimsSent.length + buckets.claimsReceived.length
  if (total === 0) return <EmptyTab note="Nothing here yet — post a lost or found report to get started." />
  return (
    <>
      <Section title="My Lost Reports" items={buckets.lost} />
      <Section title="My Found Reports" items={buckets.found} />
      <Section title="My Claim Requests (sent)" items={buckets.claimsSent} />
      <Section title="Claim Requests received" items={buckets.claimsReceived} />
    </>
  )
}

function BarterTab({ buckets }) {
  const total = buckets.posts.length + buckets.requests.length
  if (total === 0) return <EmptyTab note="No barter activity yet." />
  return (
    <>
      <Section title="My barter posts" items={buckets.posts} />
      <Section title="My trade requests" items={buckets.requests} />
    </>
  )
}

function AuctionsTab({ buckets }) {
  const total = buckets.mine.length + buckets.bids.active.length
    + buckets.bids.won.length + buckets.bids.lost.length
  if (total === 0) return <EmptyTab note="No auctions yet." />
  return (
    <>
      <Section title="My auctions (as owner)" items={buckets.mine} />
      <Section title="My bids — Active" items={buckets.bids.active} />
      <Section title="My bids — Won" items={buckets.bids.won} />
      <Section title="My bids — Lost" items={buckets.bids.lost} />
    </>
  )
}

// ============================================================================
// Bucket logic
// ============================================================================

function bucketize(items) {
  const out = {
    lostfound: { lost: [], found: [], claimsSent: [], claimsReceived: [] },
    barter:    { posts: [], requests: [] },
    auctions:  { mine: [], bids: { active: [], won: [], lost: [] } },
  }
  for (const it of items) {
    switch (it.kind) {
      case 'REPORT_POSTED':
      case 'REPORT_RESOLVED':
        if (it.reportType === 'LOST') out.lostfound.lost.push(it)
        else if (it.reportType === 'FOUND') out.lostfound.found.push(it)
        break
      case 'CLAIM_SUBMITTED':
      case 'CLAIM_ANSWERED':
        out.lostfound.claimsSent.push(it)
        break
      case 'CLAIM_RECEIVED':
      case 'CLAIM_RESPONDED':
        out.lostfound.claimsReceived.push(it)
        break
      case 'OFFER_RECEIVED':
      case 'OFFER_RESPONDED':
        out.barter.posts.push(it) // activity on listings the user owns
        break
      case 'OFFER_SUBMITTED':
      case 'OFFER_ANSWERED':
        out.barter.requests.push(it) // activity on offers the user sent
        break
      case 'AUCTION_STARTED':
      case 'AUCTION_RESOLVED':
        out.auctions.mine.push(it)
        break
      case 'AUCTION_BID_PLACED': {
        const o = (it.bidOutcome || 'ACTIVE').toLowerCase()
        if (o === 'won') out.auctions.bids.won.push(it)
        else if (o === 'lost') out.auctions.bids.lost.push(it)
        else out.auctions.bids.active.push(it)
        break
      }
      default:
        break
    }
  }
  return out
}

// ============================================================================
// Shared row UI
// ============================================================================

function Section({ title, items }) {
  if (!items.length) return null
  return (
    <section className="stack-sm">
      <h2 className="eyebrow" style={{ marginBottom: 4 }}>{title}</h2>
      <div className="timeline">
        {items.map((item, i) => <Row key={i} item={item} />)}
      </div>
    </section>
  )
}

function Row({ item }) {
  const navigate = useNavigate()
  return (
    <button
      type="button"
      className="timeline__row"
      onClick={() => item.link && navigate(item.link)}
    >
      <div className="timeline__marker" aria-hidden="true" />
      <div className="timeline__content">
        <div className="timeline__head">
          <span className="badge badge--muted">
            {ACTIVITY_LABELS[item.kind] || item.kind}
          </span>
          <span className="small muted">{formatTime(item.timestamp)}</span>
        </div>
        <p className="timeline__title">{item.title}</p>
        {item.subtitle && (
          <p className="small muted" style={{ marginTop: 2 }}>{item.subtitle}</p>
        )}
      </div>
    </button>
  )
}

function EmptyTab({ note }) {
  return (
    <section className="form-card">
      <p className="muted">{note}</p>
    </section>
  )
}
