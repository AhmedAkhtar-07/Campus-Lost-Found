import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { barterApi } from '../api/barter'
import { prettyEnum } from '../api/reports'

export default function MyBarter() {
  const [tab, setTab] = useState('listings')
  const [listings, setListings] = useState([])
  const [outgoing, setOutgoing] = useState([])
  const [incoming, setIncoming] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    Promise.all([
      barterApi.mine(),
      barterApi.outgoingOffers(),
      barterApi.incomingOffers(),
    ])
      .then(([l, o, i]) => { setListings(l); setOutgoing(o); setIncoming(i) })
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [])

  // Group incoming offers by listing so each card can show its own requesters.
  const requestsByListing = useMemo(() => {
    const m = new Map()
    for (const o of incoming) {
      if (!m.has(o.listingId)) m.set(o.listingId, [])
      m.get(o.listingId).push(o)
    }
    return m
  }, [incoming])

  // Total requests received across all my listings — used in tab count + empty state.
  const totalRequests = incoming.length

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="cluster" style={{ justifyContent: 'space-between' }}>
            <div className="stack-sm">
              <span className="eyebrow">My barter</span>
              <h1 className="display">My <span className="italic-fancy">trades</span></h1>
              <p className="muted">Trade requests on your listings, plus offers you've sent.</p>
            </div>
            <Link to="/barter/new" className="btn btn--pill">Create Barter Post</Link>
          </div>

          <div className="chip-group">
            <button onClick={() => setTab('listings')}
              className={`chip ${tab === 'listings' ? 'chip--active' : ''}`}>
              Trade Requests Received ({totalRequests})
            </button>
            <button onClick={() => setTab('offers')}
              className={`chip ${tab === 'offers' ? 'chip--active' : ''}`}>
              My offers ({outgoing.length})
            </button>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : tab === 'listings' ? (
            listings.length === 0 ? (
              <div className="empty-state">
                <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No trade requests received.</p>
                <p className="muted">Once someone proposes a trade on one of your listings, it'll show up here. Create a barter post to start receiving offers.</p>
              </div>
            ) : (
              <div className="claim-list">
                {listings.map((l) => {
                  const reqs = requestsByListing.get(l.id) || []
                  return (
                    <Link key={l.id} to={`/barter/${l.id}`} className="claim-row">
                      {l.photoUrls?.length > 0 && (
                        <div className="claim-row__thumb">
                          <img src={l.photoUrls[0]} alt="" />
                        </div>
                      )}
                      <div className="claim-row__body">
                        <div className="cluster" style={{ gap: 8 }}>
                          <StatusBadge value={l.status} kind="barter" />
                          <span className="small muted">
                            {new Date(l.createdAt).toLocaleDateString()}
                          </span>
                          <span className="badge badge--ink">
                            {reqs.length} {reqs.length === 1 ? 'request' : 'requests'}
                          </span>
                        </div>
                        <p className="claim-row__title">{l.title}</p>
                        <p className="small muted">Wants: {l.wantsDescription}</p>
                        {reqs.length > 0 ? (
                          <p className="small muted" style={{ marginTop: 4 }}>
                            Requested by {requesterSummary(reqs)}
                          </p>
                        ) : (
                          <p className="small muted" style={{ marginTop: 4 }}>
                            No trade requests yet on this listing.
                          </p>
                        )}
                      </div>
                    </Link>
                  )
                })}
              </div>
            )
          ) : (
            outgoing.length === 0 ? (
              <div className="empty-state">
                <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>You haven't made any offers.</p>
                <p className="muted">Browse the barter market and propose a trade.</p>
              </div>
            ) : (
              <div className="claim-list">
                {outgoing.map((o) => (
                  <Link key={o.id} to={`/barter/${o.listingId}`} className="claim-row">
                    <div className="claim-row__body">
                      <div className="cluster" style={{ gap: 8 }}>
                        <StatusBadge value={o.status} kind="barter" />
                        <span className="small muted">
                          {new Date(o.createdAt).toLocaleDateString()}
                        </span>
                      </div>
                      <p className="claim-row__title">{o.listingTitle}</p>
                      <p className="small muted">You offered: "{o.offerTitle}"</p>
                    </div>
                  </Link>
                ))}
              </div>
            )
          )}
        </div>
      </main>
    </div>
  )
}

// "Asadullah, Messi, Ronaldo" — caps at 3 names, then "+ N more".
function requesterSummary(requests) {
  const names = [...new Set(requests.map((r) => r.offererName).filter(Boolean))]
  if (names.length === 0) return '—'
  if (names.length <= 3) return names.join(', ')
  const more = names.length - 3
  return `${names.slice(0, 3).join(', ')} + ${more} more`
}
