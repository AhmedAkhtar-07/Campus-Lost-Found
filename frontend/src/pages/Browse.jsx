import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { reportsApi, ITEM_CATEGORIES, prettyEnum } from '../api/reports'

export default function Browse() {
  const [filters, setFilters] = useState({ type: '', category: '', q: '' })
  const [data, setData] = useState({ items: [], totalItems: 0, page: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError(null)
    reportsApi.list(filters)
      .then((d) => { if (!cancelled) setData(d) })
      .catch((e) => { if (!cancelled) setError(e.response?.data?.message || 'Failed to load.') })
      .finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [filters.type, filters.category, filters.q])

  function setType(t) { setFilters((f) => ({ ...f, type: f.type === t ? '' : t })) }

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Feed</span>
            <h1 className="display">Browse <span className="italic-fancy">items</span></h1>
            <p className="muted">{data.totalItems} {data.totalItems === 1 ? 'item' : 'items'} circulating.</p>
          </div>

          <div className="filter-bar">
            <div className="chip-group">
              <button onClick={() => setType('')} className={`chip ${filters.type === '' ? 'chip--active' : ''}`}>All</button>
              <button onClick={() => setType('LOST')} className={`chip ${filters.type === 'LOST' ? 'chip--active' : ''}`}>Lost</button>
              <button onClick={() => setType('FOUND')} className={`chip ${filters.type === 'FOUND' ? 'chip--active' : ''}`}>Found</button>
            </div>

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

            <input
              className="input filter-bar__search"
              type="search"
              placeholder="Search title, location, description…"
              value={filters.q}
              onChange={(e) => setFilters({ ...filters, q: e.target.value })}
            />
          </div>

          {error && <div className="alert" role="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : data.items.length === 0 ? (
            <div className="empty-state">
              {filters.q || filters.type || filters.category ? (
                <>
                  <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No matching results found.</p>
                  <p className="muted">Try clearing filters or searching a different term.</p>
                </>
              ) : (
                <>
                  <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>No reports yet.</p>
                  <p className="muted">Post the first one — others will see it instantly.</p>
                </>
              )}
            </div>
          ) : (
            <div className="report-grid">
              {data.items.map((r) => (
                <Link key={r.id} to={`/reports/${r.id}`} className="report-card">
                  {r.photoUrls?.length > 0 && (
                    <div className="report-card__thumb">
                      <img src={r.photoUrls[0]} alt="" />
                    </div>
                  )}
                  <div className="report-card__body">
                    <div className="report-card__head">
                      <StatusBadge value={r.type} />
                      <span className="report-card__date">{new Date(r.itemDate).toLocaleString()}</span>
                    </div>
                    <h3 className="report-card__title">{r.title}</h3>
                    <p className="report-card__meta">
                      <strong>{prettyEnum(r.category)}</strong> &middot; {r.location}
                    </p>
                    <p className="report-card__desc">{r.description}</p>
                    <p className="report-card__by">Posted by {r.ownerName}</p>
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
