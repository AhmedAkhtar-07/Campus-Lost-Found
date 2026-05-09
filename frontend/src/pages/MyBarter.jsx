import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { barterApi } from '../api/barter'

export default function MyBarter() {
  const [tab, setTab] = useState('listings')
  const [listings, setListings] = useState([])
  const [outgoing, setOutgoing] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    Promise.all([barterApi.mine(), barterApi.outgoingOffers()])
      .then(([l, o]) => { setListings(l); setOutgoing(o) })
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="cluster" style={{ justifyContent: 'space-between' }}>
            <div className="stack-sm">
              <span className="eyebrow">My barter</span>
              <h1 className="display">My <span className="italic-fancy">trades</span></h1>
              <p className="muted">Listings you posted and offers you've made.</p>
            </div>
            <Link to="/barter/new" className="btn btn--pill">Create Barter Post</Link>
          </div>

          <div className="chip-group">
            <button onClick={() => setTab('listings')}
              className={`chip ${tab === 'listings' ? 'chip--active' : ''}`}>
              My listings ({listings.length})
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
                <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No listings yet.</p>
                <p className="muted">List something to trade.</p>
              </div>
            ) : (
              <div className="claim-list">
                {listings.map((l) => (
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
                      </div>
                      <p className="claim-row__title">{l.title}</p>
                      <p className="small muted">Wants: {l.wantsDescription}</p>
                    </div>
                  </Link>
                ))}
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
                        <StatusBadge value={o.status} />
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
