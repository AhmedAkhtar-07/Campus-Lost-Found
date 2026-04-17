import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import TopNav from '../components/TopNav'
import { activityApi, ACTIVITY_LABELS } from '../api/activity'

function formatDay(iso) {
  const d = new Date(iso)
  const today = new Date()
  const yesterday = new Date(Date.now() - 86400000)
  const ymd = (x) => x.toISOString().slice(0, 10)
  if (ymd(d) === ymd(today)) return 'Today'
  if (ymd(d) === ymd(yesterday)) return 'Yesterday'
  return d.toLocaleDateString(undefined, {
    weekday: 'short', month: 'short', day: 'numeric', year: d.getFullYear() !== today.getFullYear() ? 'numeric' : undefined,
  })
}

function formatTime(iso) {
  return new Date(iso).toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' })
}

export default function Activity() {
  const navigate = useNavigate()
  const [items, setItems] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)

  useEffect(() => { load() }, [])

  async function load() {
    setLoading(true)
    setError(null)
    try {
      setItems(await activityApi.feed())
    } catch (e) {
      setError(e.response?.data?.message || 'Failed to load activity.')
    } finally {
      setLoading(false)
    }
  }

  const grouped = items.reduce((acc, item) => {
    const day = formatDay(item.timestamp)
    if (!acc[day]) acc[day] = []
    acc[day].push(item)
    return acc
  }, {})

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <Link to="/" className="back-link">← Back to home</Link>

          <div className="stack-sm">
            <span className="eyebrow">My activity</span>
            <h1 className="display">
              Your <span className="italic-fancy">timeline</span>
            </h1>
            <p className="muted">
              A chronological view of your reports and claims.
            </p>
          </div>

          {error && <div className="alert">{error}</div>}

          {loading ? (
            <p className="italic-fancy muted">Loading…</p>
          ) : items.length === 0 ? (
            <section className="form-card">
              <p className="muted">
                No activity yet. Once you post a report or submit a claim, it'll show up here.
              </p>
            </section>
          ) : (
            Object.entries(grouped).map(([day, dayItems]) => (
              <section key={day} className="stack-sm">
                <h2 className="eyebrow" style={{ marginBottom: 4 }}>{day}</h2>
                <div className="timeline">
                  {dayItems.map((item, i) => (
                    <button
                      key={i}
                      type="button"
                      className="timeline__row"
                      onClick={() => item.link && navigate(item.link)}
                    >
                      <div className="timeline__marker" aria-hidden="true" />
                      <div className="timeline__content">
                        <div className="timeline__head">
                          <span className="badge badge--muted">
                            {ACTIVITY_LABELS[item.kind] || item.kind}
                          </span>
                          <span className="small muted">{formatTime(item.timestamp)}</span>
                        </div>
                        <p className="timeline__title">{item.title}</p>
                        {item.subtitle && (
                          <p className="small muted" style={{ marginTop: 2 }}>{item.subtitle}</p>
                        )}
                      </div>
                    </button>
                  ))}
                </div>
              </section>
            ))
          )}
        </div>
      </main>
    </div>
  )
}
