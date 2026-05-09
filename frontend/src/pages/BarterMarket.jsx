import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { barterApi } from '../api/barter'
import { ITEM_CATEGORIES, prettyEnum } from '../api/reports'
import { useAuth } from '../context/AuthContext'

// Same vocabulary as the BarterNew form (free-text on the wire, fixed picks in the UI).
const BARTER_CONDITIONS = ['Like new', 'Good', 'Fair', 'Used']

export default function BarterMarket() {
  const { user } = useAuth()
  const isAdmin = user?.role === 'ADMIN'
  const [filters, setFilters] = useState({ category: '', condition: '', q: '' })
  const [data, setData] = useState({ content: [], totalElements: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError(null)
    barterApi.browse(filters)
      .then((d) => { if (!cancelled) setData(d) })
      .catch((e) => { if (!cancelled) setError(e.response?.data?.message || 'Failed to load.') })
      .finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [filters.category, filters.condition, filters.q])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="cluster" style={{ justifyContent: 'space-between' }}>
            <div className="stack-sm">
              <span className="eyebrow">Barter market</span>
              <h1 className="display">Trade <span className="italic-fancy">items</span></h1>
              <p className="muted">{data.totalElements ?? 0} listing(s) open for trade.</p>
            </div>
            {!isAdmin && <Link to="/barter/new" className="btn btn--pill">Create Barter Post</Link>}
          </div>

          <div className="filter-bar">
            <select
              className="input filter-bar__select"
              value={filters.category}
              onChange={(e) => setFilters({ ...filters, category: e.target.value })}
            >
              <option value="">All categories</option>
              {ITEM_CATEGORIES.map((c) => (
                <option key={c} value={c}>{prettyEnum(c)}</option>
              ))}
            </select>

            <select
              className="input filter-bar__select"
              value={filters.condition}
              onChange={(e) => setFilters({ ...filters, condition: e.target.value })}
            >
              <option value="">All conditions</option>
              {BARTER_CONDITIONS.map((c) => (
                <option key={c} value={c}>{c}</option>
              ))}
            </select>

            <input
              className="input filter-bar__search"
              type="search"
              placeholder="Search title, description, what they want…"
              value={filters.q}
              onChange={(e) => setFilters({ ...filters, q: e.target.value })}
            />
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : (data.content?.length ?? 0) === 0 ? (
            <div className="empty-state">
              {filters.q || filters.category || filters.condition ? (
                <>
                  <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No matching listings found.</p>
                  <p className="muted">Try clearing filters or search a different term.</p>
                </>
              ) : (
                <>
                  <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No listings yet.</p>
                  <p className="muted">Be the first — list something you'd like to trade.</p>
                </>
              )}
            </div>
          ) : (
            <div className="report-grid">
              {data.content.map((l) => (
                <Link key={l.id} to={`/barter/${l.id}`} className="report-card">
                  {l.photoUrls?.length > 0 && (
                    <div className="report-card__thumb">
                      <img src={l.photoUrls[0]} alt="" />
                    </div>
                  )}
                  <div className="report-card__body">
                    <div className="cluster" style={{ gap: 8 }}>
                      <StatusBadge value={l.status} kind="barter" />
                      <span className="badge badge--muted">{prettyEnum(l.category)}</span>
                      {l.itemCondition && (
                        <span className="badge badge--muted">{l.itemCondition}</span>
                      )}
                      {l.isOwner && <span className="badge badge--muted">Yours</span>}
                      {!l.isOwner && l.viewerOfferStatus && (
                        <span className="badge badge--ink">
                          {l.viewerOfferStatus === 'PENDING' ? 'Offer pending' : `Offer ${l.viewerOfferStatus.toLowerCase()}`}
                        </span>
                      )}
                    </div>
                    <p className="report-card__title">{l.title}</p>
                    <p className="small muted">
                      Wants: {prettyEnum(l.wantsCategory)} — {l.wantsDescription}
                    </p>
                    <p className="small muted">
                      Posted by {l.ownerName} · {new Date(l.createdAt).toLocaleDateString()}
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
