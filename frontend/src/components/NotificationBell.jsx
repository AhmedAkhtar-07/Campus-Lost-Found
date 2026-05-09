import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { notificationsApi } from '../api/notifications'

function timeAgo(iso) {
  const s = Math.floor((Date.now() - new Date(iso).getTime()) / 1000)
  if (s < 60) return 'just now'
  if (s < 3600) return `${Math.floor(s / 60)}m ago`
  if (s < 86400) return `${Math.floor(s / 3600)}h ago`
  return `${Math.floor(s / 86400)}d ago`
}

export default function NotificationBell() {
  const [count, setCount] = useState(0)
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(false)
  const wrapRef = useRef(null)
  const navigate = useNavigate()

  async function refreshCount() {
    try {
      setCount(await notificationsApi.unreadCount())
    } catch {/* ignore */}
  }

  async function loadRecent() {
    setLoading(true)
    try {
      const page = await notificationsApi.list(0, 6)
      setItems(page.content || [])
    } catch {/* ignore */}
    finally { setLoading(false) }
  }

  useEffect(() => {
    refreshCount()
    const t = setInterval(refreshCount, 30000)
    return () => clearInterval(t)
  }, [])

  useEffect(() => {
    if (!open) return
    // UC-09 step 2: opening the panel marks all unread as read and clears the counter.
    // Items keep their visual unread dot in the dropdown render below for the current view,
    // so the user can still see what's new even though the count has been cleared.
    loadRecent().then(() => {
      if (count > 0) {
        notificationsApi.markAllRead().catch(() => { /* ignore */ })
        setCount(0)
      }
    })
    function onClick(e) {
      if (wrapRef.current && !wrapRef.current.contains(e.target)) setOpen(false)
    }
    document.addEventListener('mousedown', onClick)
    return () => document.removeEventListener('mousedown', onClick)
  }, [open])

  async function handleItemClick(n) {
    setOpen(false)
    if (!n.read) {
      try { await notificationsApi.markRead(n.id) } catch {/* ignore */}
      refreshCount()
    }
    if (n.link) navigate(n.link)
  }

  async function handleMarkAll() {
    try {
      await notificationsApi.markAllRead()
      setItems((xs) => xs.map((x) => ({ ...x, read: true })))
      setCount(0)
    } catch {/* ignore */}
  }

  return (
    <div className="bell" ref={wrapRef}>
      <button
        type="button"
        className="bell__btn"
        aria-label={`Notifications${count > 0 ? ` (${count} unread)` : ''}`}
        onClick={() => setOpen((v) => !v)}
      >
        <BellIcon />
        {count > 0 && <span className="bell__badge">{count > 99 ? '99+' : count}</span>}
      </button>

      {open && (
        <div className="bell__dropdown" role="menu">
          <div className="bell__header">
            <span className="eyebrow">Notifications</span>
            {count > 0 && (
              <button className="btn btn--ghost btn--sm" onClick={handleMarkAll}>
                Mark all read
              </button>
            )}
          </div>
          {loading && <p className="small muted" style={{ padding: 'var(--s-3)' }}>Loading…</p>}
          {!loading && items.length === 0 && (
            <p className="small muted" style={{ padding: 'var(--s-4)', textAlign: 'center' }}>
              No notifications yet.
            </p>
          )}
          {!loading && items.map((n) => (
            <button
              key={n.id}
              type="button"
              className={`bell__item${n.read ? '' : ' bell__item--unread'}`}
              onClick={() => handleItemClick(n)}
            >
              <div className="bell__item-title">
                {!n.read && <span className="bell__dot" aria-hidden="true" />}
                {n.title}
              </div>
              {n.body && <div className="small muted bell__item-body">{n.body}</div>}
              <div className="small muted" style={{ marginTop: 4 }}>{timeAgo(n.createdAt)}</div>
            </button>
          ))}
          <div className="bell__footer">
            <Link to="/notifications" className="small" onClick={() => setOpen(false)}>
              See all notifications →
            </Link>
          </div>
        </div>
      )}
    </div>
  )
}

function BellIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none"
         stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"
         aria-hidden="true">
      <path d="M6 8a6 6 0 1 1 12 0c0 7 3 9 3 9H3s3-2 3-9" />
      <path d="M10.3 21a1.94 1.94 0 0 0 3.4 0" />
    </svg>
  )
}
