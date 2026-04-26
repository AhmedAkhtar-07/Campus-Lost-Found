import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { claimsApi } from '../api/claims'

export default function MyClaims() {
  const [tab, setTab] = useState('incoming')
  const [incoming, setIncoming] = useState([])
  const [outgoing, setOutgoing] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    Promise.all([claimsApi.incoming(), claimsApi.outgoing()])
      .then(([i, o]) => { setIncoming(i); setOutgoing(o) })
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [])

  const items = tab === 'incoming' ? incoming : outgoing

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">My claims</span>
            <h1 className="display">My <span className="italic-fancy">claims</span></h1>
            <p className="muted">
              Items you're trying to claim back, and people who want to claim items you found.
            </p>
          </div>

          <div className="chip-group">
            <button
              onClick={() => setTab('incoming')}
              className={`chip ${tab === 'incoming' ? 'chip--active' : ''}`}
              title="People who submitted claims on the items you reported as found"
            >
              Claims on my finds ({incoming.length})
            </button>
            <button
              onClick={() => setTab('outgoing')}
              className={`chip ${tab === 'outgoing' ? 'chip--active' : ''}`}
              title="Items you found on the feed and submitted a claim for"
            >
              My claim requests ({outgoing.length})
            </button>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : items.length === 0 ? (
            <div className="empty-state">
              <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>
                {tab === 'incoming' ? 'No one has claimed your found items yet.' : "You haven't claimed anything yet."}
              </p>
              <p className="muted">
                {tab === 'incoming'
                  ? 'When someone thinks an item you found is theirs and submits a claim, it shows up here for you to accept or reject.'
                  : 'Browse the feed for found items that look like yours and submit a claim to get them back.'}
              </p>
            </div>
          ) : (
            <div className="claim-list">
              {items.map((c) => (
                <Link key={c.id} to={`/claims/${c.id}`} className="claim-row">
                  {c.reportThumbnailUrl && (
                    <div className="claim-row__thumb">
                      <img src={c.reportThumbnailUrl} alt="" />
                    </div>
                  )}
                  <div className="claim-row__body">
                    <div className="cluster" style={{ gap: 8 }}>
                      <StatusBadge value={
                        c.reportStatus === 'RETURNED' ? 'COMPLETED'
                        : c.reportStatus === 'CANCELLED' ? 'CANCELLED'
                        : c.status
                      } />
                      <span className="small muted">
                        {new Date(c.createdAt).toLocaleDateString()}
                      </span>
                    </div>
                    <p className="claim-row__title">{c.reportTitle}</p>
                    <p className="small muted">
                      {tab === 'incoming'
                        ? <><strong>{c.claimantName}</strong> says it's theirs</>
                        : <>You're claiming this from <strong>{c.finderName}</strong></>}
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
