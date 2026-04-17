import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import TopNav from '../components/TopNav'
import { notificationsApi, NOTIFICATION_LABELS } from '../api/notifications'

function timeAgo(iso) {
  const s = Math.floor((Date.now() - new Date(iso).getTime()) / 1000)
  if (s < 60) return 'just now'
  if (s < 3600) return `${Math.floor(s / 60)}m ago`
  if (s < 86400) return `${Math.floor(s / 3600)}h ago`
  return `${Math.floor(s / 86400)}d ago`
}

export default function Notifications() {
  const navigate = useNavigate()
  const [items, setItems] = useState([])
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(1)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => { load(page) }, [page])

  async function load(p) {
    setLoading(true)
    setError(null)
    try {
      const data = await notificationsApi.list(p, 25)
      setItems(data.content || [])
      setTotalPages(data.totalPages || 1)
    } catch (e) {
      setError(e.response?.data?.message || 'Failed to load notifications.')
    } finally {
      setLoading(false)
    }
  }

  async function markAll() {
    setBusy(true)
    try {
      await notificationsApi.markAllRead()
      setItems((xs) => xs.map((x) => ({ ...x, read: true })))
    } catch {/* ignore */}
    finally { setBusy(false) }
  }

  async function openItem(n) {
    if (!n.read) {
      try { await notificationsApi.markRead(n.id) } catch {/* ignore */}
      setItems((xs) => xs.map((x) => x.id === n.id ? { ...x, read: true } : x))
    }
    if (n.link) navigate(n.link)
  }

  async function remove(id) {
    if (!window.confirm('Delete this notification?')) return
    setBusy(true)
    try {
      await notificationsApi.delete(id)
      setItems((xs) => xs.filter((x) => x.id !== id))
    } catch (e) {
      setError(e.response?.data?.message || 'Could not delete.')
    } finally { setBusy(false) }
  }

  const hasUnread = items.some((n) => !n.read)

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/" className="back-link">← Back to home</Link>

          <div className="stack-sm">
            <span className="eyebrow">Notifications</span>
            <h1 className="display">
              Your <span className="italic-fancy">activity</span>
            </h1>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="italic-fancy muted">Loading…</p>
          ) : items.length === 0 ? (
            <section className="form-card">
              <p className="muted">You have no notifications yet. Activity on your reports and claims will show up here.</p>
            </section>
          ) : (
            <>
              <div className="cluster" style={{ justifyContent: 'flex-end' }}>
                {hasUnread && (
                  <button className="btn btn--ghost btn--sm" onClick={markAll} disabled={busy}>
                    Mark all as read
                  </button>
                )}
              </div>

              <section className="form-card" style={{ padding: 0 }}>
                {items.map((n) => (
                  <div
                    key={n.id}
                    className={`notif-row${n.read ? '' : ' notif-row--unread'}`}
                  >
                    <button
                      type="button"
                      className="notif-row__main"
                      onClick={() => openItem(n)}
                    >
                      <div className="notif-row__title">
                        {!n.read && <span className="bell__dot" aria-hidden="true" />}
                        <span className="badge badge--muted" style={{ marginRight: 8 }}>
                          {NOTIFICATION_LABELS[n.type] || n.type}
                        </span>
                        {n.title}
                      </div>
                      {n.body && <p className="small muted" style={{ marginTop: 4 }}>{n.body}</p>}
                      <p className="small muted" style={{ marginTop: 4 }}>{timeAgo(n.createdAt)}</p>
                    </button>
                    <button
                      type="button"
                      className="btn btn--ghost btn--sm"
                      onClick={() => remove(n.id)}
                      disabled={busy}
                      aria-label="Delete"
                    >
                      Delete
                    </button>
                  </div>
                ))}
              </section>

              {totalPages > 1 && (
                <div className="cluster" style={{ justifyContent: 'center' }}>
                  <button
                    className="btn btn--ghost btn--sm"
                    disabled={page === 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    ← Previous
                  </button>
                  <span className="small muted">Page {page + 1} of {totalPages}</span>
                  <button
                    className="btn btn--ghost btn--sm"
                    disabled={page >= totalPages - 1}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next →
                  </button>
                </div>
              )}
            </>
          )}
        </div>
      </main>
    </div>
  )
}
