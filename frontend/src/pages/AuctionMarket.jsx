import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { auctionsApi } from '../api/auctions'

function timeLabel(iso, status) {
  if (status !== 'LIVE') return null
  const ms = new Date(iso).getTime() - Date.now()
  if (ms <= 0) return 'ending soon'
  const m = Math.floor(ms / 60000)
  if (m < 60) return `${m}m left`
  const h = Math.floor(m / 60)
  if (h < 24) return `${h}h left`
  return `${Math.floor(h / 24)}d left`
}

export default function AuctionMarket() {
  const [data, setData] = useState({ content: [], totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    let cancelled = false
    auctionsApi.browse({ size: 30 })
      .then((d) => { if (!cancelled) setData(d) })
      .catch((e) => { if (!cancelled) setError(e.response?.data?.message || 'Failed to load.') })
      .finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Auctions</span>
            <h1 className="display">Bid on <span className="italic-fancy">unclaimed items</span></h1>
            <p className="muted">{data.totalElements ?? 0} auction(s) — live and recently ended.</p>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : (data.content?.length ?? 0) === 0 ? (
            <div className="empty-state">
              <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No auctions yet.</p>
              <p className="muted">Items appear here when finders auction unclaimed FOUND posts (10+ days old).</p>
            </div>
          ) : (
            <div className="report-grid">
              {data.content.map((a) => (
                <Link key={a.id} to={`/auctions/${a.id}`} className="report-card">
                  {a.thumbnailUrl && (
                    <div className="report-card__thumb">
                      <img src={a.thumbnailUrl} alt="" />
                    </div>
                  )}
                  <div className="report-card__body">
                    <div className="cluster" style={{ gap: 8 }}>
                      <StatusBadge value={a.status} kind="auction" />
                      {timeLabel(a.endsAt, a.status) && (
                        <span className="badge badge--muted">{timeLabel(a.endsAt, a.status)}</span>
                      )}
                    </div>
                    <p className="report-card__title">{a.reportTitle}</p>
                    <p className="small muted">
                      Current: <strong>PKR {a.currentBid ?? a.startingPrice}</strong>
                      {a.currentBidderName ? ` · by ${a.currentBidderName}` : ' · no bids yet'}
                    </p>
                    <p className="small muted">By {a.finderName}</p>
                  </div>
                </Link>
              ))}
            </div>
          )}
        </div>
      </main>
    </div>
  )
}
