import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'

export default function AdminUsers() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [err, setErr] = useState(null)
  const [q, setQ] = useState('')
  const [status, setStatus] = useState('')
  const [page, setPage] = useState(0)

  async function load() {
    setLoading(true)
    try {
      const params = { page, size: 20 }
      if (q.trim()) params.q = q.trim()
      if (status) params.status = status
      setData(await adminApi.listUsers(params))
      setErr(null)
    } catch (e) {
      setErr(e.response?.data?.message || 'Could not load users.')
    } finally { setLoading(false) }
  }

  useEffect(() => { load() }, [page, status])

  function submitSearch(e) {
    e.preventDefault()
    setPage(0)
    load()
  }

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Admin</span>
            <h1 className="display">Manage <span className="italic-fancy">users</span></h1>
            <p className="muted">All accounts. Newest first.</p>
            <p className="small muted" style={{ marginTop: 4 }}>
              Click a user to open their profile — block / unblock actions live there.
            </p>
          </div>

          <section className="form-card">
            <form onSubmit={submitSearch} className="cluster" style={{ gap: 'var(--s-3)' }}>
              <input className="input" placeholder="Search name or email"
                value={q} onChange={(e) => setQ(e.target.value)} style={{ flex: 1 }} />
              <select className="input" value={status} onChange={(e) => { setStatus(e.target.value); setPage(0) }}>
                <option value="">All statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="BLOCKED">Blocked</option>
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
                  <tr>
                    <th>Name</th>
                    <th>Email</th>
                    <th>Role</th>
                    <th>Status</th>
                    <th>Joined</th>
                    <th>Reports</th>
                    <th>Barters</th>
                    <th>Auctions</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.length === 0 && (
                    <tr><td colSpan={8} className="muted">No users match.</td></tr>
                  )}
                  {data.content.map((u) => (
                    <tr key={u.id}>
                      <td><Link to={`/admin/users/${u.id}`}>{u.name}</Link></td>
                      <td>{u.email}</td>
                      <td>{u.role}</td>
                      <td>
                        <span className={u.accountStatus === 'BLOCKED' ? 'tag tag--warn' : 'tag'}>
                          {u.accountStatus}
                        </span>
                      </td>
                      <td>{new Date(u.joinDate).toLocaleDateString()}</td>
                      <td>{u.reportCount}</td>
                      <td>{u.barterCount}</td>
                      <td>{u.auctionCount}</td>
                    </tr>
                  ))}
                </tbody>
              </table>

              {data.totalPages > 1 && (
                <div className="cluster" style={{ marginTop: 12, justifyContent: 'center' }}>
                  <button className="btn btn--ghost btn--sm" disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}>Prev</button>
                  <span className="muted small">Page {data.page + 1} of {data.totalPages}</span>
                  <button className="btn btn--ghost btn--sm" disabled={page >= data.totalPages - 1}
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
