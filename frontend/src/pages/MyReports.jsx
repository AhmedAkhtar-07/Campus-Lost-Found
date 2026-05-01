import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { reportsApi, prettyEnum } from '../api/reports'

export default function MyReports() {
  const [data, setData] = useState({ items: [], totalItems: 0 })
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => {
    reportsApi.mine()
      .then(setData)
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [])

  const ACTIVE_STATUSES = new Set(['ACTIVE', 'CLAIMED', 'AWAITING_RECEIPT'])
  const active = data.items.filter((r) => ACTIVE_STATUSES.has(r.status))
  const resolved = data.items.filter((r) => !ACTIVE_STATUSES.has(r.status))

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="cluster" style={{ justifyContent: 'space-between', alignItems: 'flex-end' }}>
            <div className="stack-sm">
              <span className="eyebrow">Your activity</span>
              <h1 className="display">My <span className="italic-fancy">reports</span></h1>
              <p className="muted">{data.totalItems} total · {active.length} active · {resolved.length} resolved</p>
            </div>
            <Link to="/reports/new" className="btn btn--pill">+ New report</Link>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="muted italic-fancy">Loading…</p>
          ) : data.items.length === 0 ? (
            <div className="empty-state">
              <p className="display" style={{ fontSize: 'var(--fs-lg)' }}>You haven't posted anything yet.</p>
              <Link to="/reports/new" className="btn btn--pill" style={{ marginTop: 16 }}>Post your first report</Link>
            </div>
          ) : (
            <>
              <ReportSection title="Active" items={active} />
              {resolved.length > 0 && <ReportSection title="Resolved" items={resolved} />}
            </>
          )}
        </div>
      </main>
    </div>
  )
}

function ReportSection({ title, items }) {
  if (items.length === 0) return null
  return (
    <section className="stack">
      <h2 style={{ fontSize: 'var(--fs-md)', textTransform: 'uppercase', letterSpacing: '0.18em', color: 'var(--color-muted)', fontWeight: 500 }}>
        {title}
      </h2>
      <div className="report-grid">
        {items.map((r) => (
          <Link key={r.id} to={`/reports/${r.id}`} className="report-card">
            {r.photoUrls?.length > 0 && (
              <div className="report-card__thumb">
                <img src={r.photoUrls[0]} alt="" />
              </div>
            )}
            <div className="report-card__body">
              <div className="report-card__head">
                <StatusBadge value={r.type} />
                <StatusBadge value={r.status} />
              </div>
              <h3 className="report-card__title">{r.title}</h3>
              <p className="report-card__meta">
                <strong>{prettyEnum(r.category)}</strong> · {r.location}
              </p>
              <p className="report-card__desc">{r.description}</p>
            </div>
          </Link>
        ))}
      </div>
    </section>
  )
}
