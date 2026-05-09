import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'

// Maps the backend kind enum to a friendlier label + the public route the
// admin can click through to see the affected user/content.
const KIND_LABEL = {
  DELETE_REPORT: 'Removed report',
  DELETE_BARTER: 'Removed barter',
  DELETE_AUCTION: 'Removed auction',
  BLOCK_USER:    'Blocked user',
  UNBLOCK_USER:  'Unblocked user',
}
function targetLink(kind, targetId) {
  if (kind === 'DELETE_REPORT')  return null // gone — keep label only
  if (kind === 'DELETE_BARTER')  return null
  if (kind === 'DELETE_AUCTION') return null
  if (kind === 'BLOCK_USER' || kind === 'UNBLOCK_USER') return `/admin/users/${targetId}`
  return null
}

export default function AdminAuditLog() {
  const [data, setData] = useState(null)
  const [loading, setLoading] = useState(true)
  const [err, setErr] = useState(null)
  const [page, setPage] = useState(0)

  async function load() {
    setLoading(true)
    try {
      setData(await adminApi.auditLog({ page, size: 50 }))
      setErr(null)
    } catch (e) {
      setErr(e.response?.data?.message || 'Could not load the audit log.')
    } finally { setLoading(false) }
  }
  useEffect(() => { load() }, [page])

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Admin</span>
            <h1 className="display">Audit <span className="italic-fancy">log</span></h1>
            <p className="muted">
              Every moderation action — block, unblock, content removal — recorded with
              admin, target, reason and timestamp. Newest first.
            </p>
          </div>

          {err && <p className="error">{err}</p>}
          {loading && <p className="muted">Loading…</p>}

          {!loading && data && (data.content?.length ?? 0) === 0 && (
            <section className="form-card">
              <p className="muted">
                No moderation actions yet. Once an admin blocks a user or removes content,
                it'll show up here.
              </p>
            </section>
          )}

          {!loading && data && data.content?.length > 0 && (
            <section className="form-card">
              <table className="admin-table">
                <thead>
                  <tr>
                    <th>When</th>
                    <th>Action</th>
                    <th>Target</th>
                    <th>Admin ID</th>
                    <th>Reason</th>
                  </tr>
                </thead>
                <tbody>
                  {data.content.map((row) => {
                    const link = targetLink(row.kind, row.targetId)
                    const targetCell = (
                      <>
                        <strong>{row.targetLabel || `#${row.targetId}`}</strong>
                        <span className="small muted"> · id {row.targetId}</span>
                      </>
                    )
                    return (
                      <tr key={row.id}>
                        <td title={new Date(row.createdAt).toISOString()}>
                          {new Date(row.createdAt).toLocaleString()}
                        </td>
                        <td>
                          <span className={`tag ${row.kind.startsWith('DELETE') ? 'tag--warn' : ''}`}>
                            {KIND_LABEL[row.kind] || row.kind}
                          </span>
                        </td>
                        <td>{link ? <Link to={link}>{targetCell}</Link> : targetCell}</td>
                        <td title={row.adminName || ''}>
                          {row.adminId != null ? `id ${row.adminId}` : '—'}
                        </td>
                        <td>
                          {row.reason
                            ? <span style={{ whiteSpace: 'pre-wrap' }}>{row.reason}</span>
                            : <span className="muted small">—</span>}
                        </td>
                      </tr>
                    )
                  })}
                </tbody>
              </table>

              {data.totalPages > 1 && (
                <div className="cluster" style={{ marginTop: 12, justifyContent: 'center' }}>
                  <button className="btn btn--ghost btn--sm" disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}>Prev</button>
                  <span className="muted small">
                    Page {data.page + 1} of {data.totalPages} · {data.totalElements} total
                  </span>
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
