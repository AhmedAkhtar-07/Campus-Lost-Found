import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { auctionsApi } from '../api/auctions'

export default function MyAuctions() {
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    auctionsApi.mine()
      .then(setItems)
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">My auctions</span>
            <h1 className="display">Your <span className="italic-fancy">auctions</span> &amp; bids</h1>
            <p className="muted">Auctions you started and ones you've bid on.</p>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : items.length === 0 ? (
            <div className="empty-state">
              <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>Nothing yet.</p>
              <p className="muted">
                Start an auction from a FOUND report (10+ days old) or browse <Link to="/auctions">live auctions</Link>.
              </p>
            </div>
          ) : (
            <div className="claim-list">
              {items.map((a) => (
                <Link key={a.id} to={`/auctions/${a.id}`} className="claim-row">
                  {a.thumbnailUrl && (
                    <div className="claim-row__thumb">
                      <img src={a.thumbnailUrl} alt="" />
                    </div>
                  )}
                  <div className="claim-row__body">
                    <div className="cluster" style={{ gap: 8 }}>
                      <StatusBadge value={a.status} kind="auction" />
                      <span className="small muted">{new Date(a.startsAt).toLocaleDateString()}</span>
                    </div>
                    <p className="claim-row__title">{a.reportTitle}</p>
                    <p className="small muted">
                      Current: PKR {a.currentBid ?? a.startingPrice}
                      {a.currentBidderName ? ` · by ${a.currentBidderName}` : ''}
                    </p>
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
