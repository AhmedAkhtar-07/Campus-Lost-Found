import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'

const REPORT_STATUS = ['', 'ACTIVE', 'CLAIMED', 'IN_AUCTION', 'RETURNED', 'CANCELLED', 'EXPIRED']
const BARTER_STATUS = ['', 'ACTIVE', 'AGREED', 'COMPLETED', 'CANCELLED']
const AUCTION_STATUS = ['', 'LIVE', 'ENDED', 'PAID', 'COMPLETED', 'CANCELLED']

export default function AdminModeration() {
  const [tab, setTab] = useState('reports')
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [err, setErr] = useState(null)
  const [filters, setFilters] = useState({ q: '', status: '', type: '' })
  const [page, setPage] = useState(0)

  async function load() {
    setLoading(true)
    try {
      const params = { page, size: 20 }
      if (filters.q.trim()) params.q = filters.q.trim()
      if (filters.status) params.status = filters.status
      if (tab === 'reports' && filters.type) params.type = filters.type
      let res
      if (tab === 'reports') res = await adminApi.listReports(params)
      else if (tab === 'barters') res = await adminApi.listBarters(params)
      else res = await adminApi.listAuctions(params)
      setData(res)
      setErr(null)
    } catch (e) {
      setErr(e.response?.data?.message || 'Could not load.')
    } finally { setLoading(false) }
  }

  useEffect(() => { load() }, [tab, page, filters.status, filters.type])

  function switchTab(next) {
    setTab(next)
    setPage(0)
    setFilters({ q: '', status: '', type: '' })
    setData(null)
  }

  function submitSearch(e) {
    e.preventDefault()
    setPage(0)
    load()
  }

  const items = data ? (data.items || data.content || []) : []
  const totalPages = data ? (data.totalPages || 0) : 0
  const totalItems = data ? (data.totalItems ?? data.totalElements ?? 0) : 0

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Admin</span>
            <h1 className="display">Content <span className="italic-fancy">moderation</span></h1>
            <p className="muted">All content across every status. Sorted by most recent.</p>
            <p className="small muted" style={{ marginTop: 4 }}>
              Click any row to open the full item — moderation actions (delete, view creator, return to list) live there.
            </p>
          </div>

          <div className="stack-sm">
            <span className="small muted" style={{ letterSpacing: '0.12em', textTransform: 'uppercase' }}>
              Filter content by type
            </span>
            <div className="cluster" style={{ gap: 'var(--s-2)' }}>
              <TabBtn active={tab === 'reports'} onClick={() => switchTab('reports')}>Lost &amp; Found</TabBtn>
              <TabBtn active={tab === 'barters'} onClick={() => switchTab('barters')}>Barter listings</TabBtn>
              <TabBtn active={tab === 'auctions'} onClick={() => switchTab('auctions')}>Auctions</TabBtn>
            </div>
          </div>

          <section className="form-card">
            <form onSubmit={submitSearch} className="cluster" style={{ gap: 'var(--s-3)' }}>
              {tab !== 'auctions' && (
                <input className="input" placeholder="Search title / description"
                  value={filters.q} onChange={(e) => setFilters({ ...filters, q: e.target.value })}
                  style={{ flex: 1, minWidth: 200 }} />
              )}
              {tab === 'reports' && (
                <select className="input" value={filters.type}
                  onChange={(e) => { setFilters({ ...filters, type: e.target.value }); setPage(0) }}>
                  <option value="">All types</option>
                  <option value="LOST">Lost</option>
                  <option value="FOUND">Found</option>
                </select>
              )}
              <select className="input" value={filters.status}
                onChange={(e) => { setFilters({ ...filters, status: e.target.value }); setPage(0) }}>
                {(tab === 'reports' ? REPORT_STATUS : tab === 'barters' ? BARTER_STATUS : AUCTION_STATUS).map((s) => (
                  <option key={s || 'all'} value={s}>{s || 'All statuses'}</option>
                ))}
              </select>
              <button className="btn btn--sm" type="submit">Search</button>
            </form>
          </section>

          {err && <p className="error">{err}</p>}
          {loading && <p className="muted">Loading…</p>}

          {!loading && data && (
            <section className="form-card">
              <table className="admin-table">
                <thead>
                  {tab === 'reports' && (
                    <tr><th>Title</th><th>Type</th><th>Category</th><th>Status</th><th>Owner</th><th>Posted</th></tr>
                  )}
                  {tab === 'barters' && (
                    <tr><th>Title</th><th>Category</th><th>Wants</th><th>Status</th><th>Owner</th><th>Posted</th></tr>
                  )}
                  {tab === 'auctions' && (
                    <tr><th>Report</th><th>Finder</th><th>Starting</th><th>Current</th><th>Status</th><th>Ends</th></tr>
                  )}
                </thead>
                <tbody>
                  {items.length === 0 && (
                    <tr><td colSpan={6} className="muted">Nothing matches.</td></tr>
                  )}
                  {tab === 'reports' && items.map((r) => (
                    <tr key={r.id}>
                      <td><Link to={`/reports/${r.id}`}>{r.title}</Link></td>
                      <td>{r.type}</td>
                      <td>{r.category}</td>
                      <td><span className="tag">{r.status}</span></td>
                      <td>{r.ownerName}</td>
                      <td>{new Date(r.createdAt).toLocaleDateString()}</td>
                    </tr>
                  ))}
                  {tab === 'barters' && items.map((b) => (
                    <tr key={b.id}>
                      <td><Link to={`/barter/${b.id}`}>{b.title}</Link></td>
                      <td>{b.category}</td>
                      <td>{b.wantsCategory}</td>
                      <td><span className="tag">{b.status}</span></td>
                      <td>{b.ownerName}</td>
                      <td>{new Date(b.createdAt).toLocaleDateString()}</td>
                    </tr>
                  ))}
                  {tab === 'auctions' && items.map((a) => (
                    <tr key={a.id}>
                      <td><Link to={`/auctions/${a.id}`}>{a.reportTitle || `Auction #${a.id}`}</Link></td>
                      <td>{a.finderName}</td>
                      <td>PKR {a.startingPrice}</td>
                      <td>PKR {a.currentBid ?? '—'}</td>
                      <td><span className="tag">{a.status}</span></td>
                      <td>{a.endsAt ? new Date(a.endsAt).toLocaleDateString() : '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {totalPages > 1 && (
                <div className="cluster" style={{ marginTop: 12, justifyContent: 'center' }}>
                  <button className="btn btn--ghost btn--sm" disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}>Prev</button>
                  <span className="muted small">Page {page + 1} of {totalPages} · {totalItems} total</span>
                  <button className="btn btn--ghost btn--sm" disabled={page >= totalPages - 1}
                    onClick={() => setPage((p) => p + 1)}>Next</button>
                </div>
              )}
            </section>
          )}
        </div>
      </main>
    </div>
  )
}

function TabBtn({ active, children, onClick }) {
  return (
    <button className={`btn btn--sm ${active ? '' : 'btn--ghost'}`} onClick={onClick}>{children}</button>
  )
}
