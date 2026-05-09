import { useEffect, useState } from 'react'
import {
  CartesianGrid, Legend, Line, LineChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'

export default function AdminAnalytics() {
  const [data, setData] = useState(null)
  const [err, setErr] = useState(null)
  const [loading, setLoading] = useState(true)
  const [range, setRange] = useState('all')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  // UC-21 alt step 4: optional filters across all charts.
  const [locationFilter, setLocationFilter] = useState('')
  const [userStatusFilter, setUserStatusFilter] = useState('')

  function computeRange(r) {
    const now = new Date()
    const endOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 23, 59, 59)
    if (r === 'today') {
      const start = new Date(now.getFullYear(), now.getMonth(), now.getDate())
      return { from: start.toISOString(), to: endOfToday.toISOString() }
    }
    if (r === '7d') {
      const start = new Date(now); start.setDate(now.getDate() - 7)
      return { from: start.toISOString(), to: endOfToday.toISOString() }
    }
    if (r === '30d') {
      const start = new Date(now); start.setDate(now.getDate() - 30)
      return { from: start.toISOString(), to: endOfToday.toISOString() }
    }
    if (r === 'month') {
      const start = new Date(now.getFullYear(), now.getMonth(), 1)
      return { from: start.toISOString(), to: endOfToday.toISOString() }
    }
    if (r === 'year') {
      const start = new Date(now.getFullYear(), 0, 1)
      return { from: start.toISOString(), to: endOfToday.toISOString() }
    }
    if (r === 'custom') {
      const f = parseDDMMYYYY(from)
      const t = parseDDMMYYYY(to)
      const tEnd = t ? new Date(t.getFullYear(), t.getMonth(), t.getDate(), 23, 59, 59) : null
      return {
        from: f ? f.toISOString() : null,
        to: tEnd ? tEnd.toISOString() : null,
      }
    }
    return { from: null, to: null }
  }

  async function load() {
    setLoading(true)
    try {
      const { from: f, to: t } = computeRange(range)
      const params = {}
      if (f) params.from = f
      if (t) params.to = t
      if (locationFilter.trim()) params.location = locationFilter.trim()
      if (userStatusFilter) params.userStatus = userStatusFilter
      const d = await adminApi.analytics(params)
      setData(d)
      setErr(null)
    } catch (e) {
      setErr(e.response?.data?.message || 'Could not load analytics.')
    } finally { setLoading(false) }
  }

  useEffect(() => { load() }, [range, userStatusFilter])

  function applyCustom(e) {
    e.preventDefault()
    // Validate custom dates before calling the API; otherwise an invalid date
    // (e.g. 99-99-9999) silently produces a null range and the user sees no feedback.
    const f = parseDDMMYYYY(from)
    const t = parseDDMMYYYY(to)
    if (from && !f) {
      setErr(`"From" date is invalid. Use DD-MM-YYYY (e.g. 01-05-2026).`)
      return
    }
    if (to && !t) {
      setErr(`"To" date is invalid. Use DD-MM-YYYY (e.g. 01-05-2026).`)
      return
    }
    if (f && t && t.getTime() < f.getTime()) {
      setErr(`"To" date can't be before "From" date.`)
      return
    }
    if (!from && !to) {
      setErr('Enter at least one date, or pick a preset range above.')
      return
    }
    setErr(null)
    load()
  }

  const rangeLabels = {
    all: 'All-time totals',
    today: "Today's activity",
    '7d': 'Last 7 days',
    '30d': 'Last 30 days',
    month: 'This month',
    year: 'This year',
    custom: from || to ? `${from || '(start)'} to ${to || 'today'}` : 'Custom range — pick dates',
  }

  function exportCsv() {
    if (!data) return
    const rows = [['Metric', 'Count']]
    rows.push(['Total users', data.totalUsers])
    rows.push(['Active users', data.activeUsers])
    rows.push(['Blocked users', data.blockedUsers])
    rows.push(['Total reports', data.totalReports])
    rows.push(['Total claims', data.totalClaims])
    rows.push(['Total auctions', data.totalAuctions])
    rows.push(['Total barter listings', data.totalBarters])
    rows.push(['Revenue (PKR)', Number(data.totalPaymentVolumePkr || 0)])
    const add = (label, map) => Object.entries(map || {}).forEach(([k, v]) => rows.push([`${label}: ${k}`, v]))
    add('Reports overview', data.reportsOverview)
    add('Reports by category', data.reportsByCategory)
    add('Top locations', data.topLocations)
    add('Claims by status', pickClaimStatuses(data.claimsByStatus))
    if (data.reportsOverTime) {
      Object.entries(data.reportsOverTime).forEach(([month, byType]) => {
        Object.entries(byType || {}).forEach(([t, v]) => rows.push([`Reports over time: ${month} ${t}`, v]))
      })
    }
    const csv = rows.map((r) => r.map((c) => `"${String(c).replace(/"/g, '""')}"`).join(',')).join('\n')
    const blob = new Blob([csv], { type: 'text/csv' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `analytics-${new Date().toISOString().slice(0, 10)}.csv`
    a.click()
    URL.revokeObjectURL(url)
  }

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Admin</span>
            <h1 className="display">Analytics <span className="italic-fancy">dashboard</span></h1>
            <p className="muted">Platform-wide counts · {rangeLabels[range]}</p>
          </div>

          <section className="form-card">
            <div className="cluster" style={{ gap: 'var(--s-3)', alignItems: 'flex-end', flexWrap: 'wrap' }}>
              <div className="field">
                <label className="small muted">Date range</label>
                <select className="input" value={range} onChange={(e) => setRange(e.target.value)}>
                  <option value="all">All time</option>
                  <option value="today">Today</option>
                  <option value="7d">Last 7 days</option>
                  <option value="30d">Last 30 days</option>
                  <option value="month">This month</option>
                  <option value="year">This year</option>
                  <option value="custom">Custom…</option>
                </select>
              </div>
              {range === 'custom' && (
                <form onSubmit={applyCustom} className="cluster" style={{ gap: 'var(--s-3)', alignItems: 'flex-end' }}>
                  <div className="field">
                    <label className="small muted">From (DD-MM-YYYY)</label>
                    <input type="text" inputMode="numeric" className="input input--plain-date"
                      placeholder="DD-MM-YYYY" maxLength={10} value={from}
                      onChange={(e) => setFrom(formatDate(e.target.value))} />
                  </div>
                  <div className="field">
                    <label className="small muted">To (DD-MM-YYYY)</label>
                    <input type="text" inputMode="numeric" className="input input--plain-date"
                      placeholder="DD-MM-YYYY" maxLength={10} value={to}
                      onChange={(e) => setTo(formatDate(e.target.value))} />
                  </div>
                  <button type="submit" className="btn btn--sm">Apply</button>
                </form>
              )}
              <button type="button" className="btn btn--ghost btn--sm" onClick={exportCsv} disabled={!data} style={{ marginLeft: 'auto' }}>
                Export CSV
              </button>
            </div>
            {/* UC-21 alt step 4: location + user-status filters apply to all charts. */}
            <form onSubmit={(e) => { e.preventDefault(); load() }} className="cluster"
              style={{ gap: 'var(--s-3)', alignItems: 'flex-end', flexWrap: 'wrap', marginTop: 'var(--s-3)' }}>
              <div className="field">
                <label className="small muted">Filter by location</label>
                <input className="input" type="search" placeholder="e.g. library, cs block"
                  value={locationFilter} onChange={(e) => setLocationFilter(e.target.value)}
                  style={{ minWidth: 200 }} />
              </div>
              <div className="field">
                <label className="small muted">Filter by user status</label>
                <select className="input" value={userStatusFilter}
                  onChange={(e) => setUserStatusFilter(e.target.value)}>
                  <option value="">All users</option>
                  <option value="ACTIVE">Active users only</option>
                  <option value="BLOCKED">Blocked users only</option>
                </select>
              </div>
              <button className="btn btn--sm" type="submit" disabled={loading}>Apply filters</button>
              {(locationFilter || userStatusFilter) && (
                <button type="button" className="btn btn--ghost btn--sm"
                  onClick={() => { setLocationFilter(''); setUserStatusFilter(''); }}>
                  Clear
                </button>
              )}
            </form>
          </section>

          {err && <p className="error">{err}</p>}
          {loading && <p className="muted">Loading…</p>}

          {data && (
            <>
              <section className="stats-grid">
                <StatCard label="Total users" value={data.totalUsers} />
                <StatCard label="Active users" value={data.activeUsers} />
                <StatCard label="Blocked users" value={data.blockedUsers} />
                <StatCard label="Total reports" value={data.totalReports} />
                <StatCard label="Total claims" value={data.totalClaims} />
                <StatCard label="Total auctions" value={data.totalAuctions} />
                <StatCard label="Payment volume" value={`PKR ${Number(data.totalPaymentVolumePkr || 0).toLocaleString()}`} />
                <StatCard label="Total barter listings" value={data.totalBarters} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Lost vs Found reports over time</span>
                <TimeSeries series={data.reportsOverTime || {}} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Reports overview</span>
                <p className="small muted" style={{ marginTop: 4 }}>
                  Active items split by type; resolved items split by outcome.
                </p>
                <Breakdown map={data.reportsOverview} total={data.totalReports} preserveOrder />
              </section>

              <section className="form-card">
                <span className="eyebrow">Reports by category</span>
                <Breakdown map={data.reportsByCategory} total={data.totalReports} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Most common locations</span>
                <Breakdown map={data.topLocations} total={data.totalReports} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Claims by status</span>
                <Breakdown
                  map={pickClaimStatuses(data.claimsByStatus)}
                  total={
                    Object.values(pickClaimStatuses(data.claimsByStatus) || {})
                      .reduce((a, b) => a + Number(b || 0), 0)
                  }
                />
              </section>

            </>
          )}
        </div>
      </main>
    </div>
  )
}

function formatDate(raw) {
  // Keep only digits; auto-insert dashes as user types: DD-MM-YYYY.
  const digits = raw.replace(/\D/g, '').slice(0, 8)
  if (digits.length <= 2) return digits
  if (digits.length <= 4) return `${digits.slice(0, 2)}-${digits.slice(2)}`
  return `${digits.slice(0, 2)}-${digits.slice(2, 4)}-${digits.slice(4)}`
}

function parseDDMMYYYY(s) {
  if (!s) return null
  const m = s.match(/^(\d{2})-(\d{2})-(\d{4})$/)
  if (!m) return null
  const [_, dd, mm, yyyy] = m
  const date = new Date(Number(yyyy), Number(mm) - 1, Number(dd))
  return isNaN(date.getTime()) ? null : date
}

function StatCard({ label, value }) {
  return (
    <div className="stat-card">
      <p className="stat-card__label">{label}</p>
      <p className="stat-card__value">{value}</p>
    </div>
  )
}

function TimeSeries({ series }) {
  const months = Object.keys(series || {}).sort()
  if (months.length === 0) {
    return <p className="muted small" style={{ marginTop: 8 }}>No data in this range yet.</p>
  }
  // recharts wants an array of points; we build [{month, Lost, Found}, ...].
  const data = months.map((m) => ({
    month: m,
    Lost: series[m]?.LOST || 0,
    Found: series[m]?.FOUND || 0,
  }))
  return (
    <div style={{ width: '100%', height: 300, marginTop: 12 }}>
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={data} margin={{ top: 10, right: 24, left: 0, bottom: 8 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#efeae0" />
          <XAxis dataKey="month" stroke="#7d756a" tick={{ fontSize: 12 }} />
          <YAxis allowDecimals={false} stroke="#7d756a" tick={{ fontSize: 12 }} />
          <Tooltip />
          <Legend />
          <Line type="monotone" dataKey="Lost"  stroke="#0a0a0a" strokeWidth={2} dot={{ r: 4 }} activeDot={{ r: 6 }} />
          <Line type="monotone" dataKey="Found" stroke="#7d756a" strokeWidth={2} dot={{ r: 4 }} activeDot={{ r: 6 }} />
        </LineChart>
      </ResponsiveContainer>
    </div>
  )
}

// UC-21 9: Claims chart should show Created vs Accepted vs Rejected — not Withdrawn.
function pickClaimStatuses(map) {
  if (!map) return {}
  const out = {}
  // ACCEPTED + REJECTED come straight from the backend; "Created" = total claims this period.
  if (map.ACCEPTED != null) out.ACCEPTED = map.ACCEPTED
  if (map.REJECTED != null) out.REJECTED = map.REJECTED
  if (map.PENDING != null) out.PENDING = map.PENDING
  return out
}

function Breakdown({ map, total, preserveOrder }) {
  const raw = Object.entries(map || {})
  const entries = preserveOrder ? raw : raw.sort((a, b) => b[1] - a[1])
  if (entries.length === 0) return <p className="muted small" style={{ marginTop: 8 }}>No data yet.</p>
  return (
    <div className="stack-sm" style={{ marginTop: 12 }}>
      <div className="bar-row bar-row--header">
        <span className="bar-row__label">Category</span>
        <span className="bar-row__label" style={{ textAlign: 'center' }}>Share</span>
        <span className="bar-row__value">Count · %</span>
      </div>
      {entries.map(([key, count]) => {
        const pct = total > 0 ? Math.round((count / total) * 100) : 0
        return (
          <div key={key} className="bar-row">
            <span className="bar-row__label">{key}</span>
            <div className="bar-row__track">
              <div className="bar-row__fill" style={{ width: `${pct}%` }} />
            </div>
            <span className="bar-row__value">{count} · {pct}%</span>
          </div>
        )
      })}
      <p className="small muted" style={{ marginTop: 8, textAlign: 'right' }}>
        Total: <strong>{total}</strong>
      </p>
    </div>
  )
}
