import { useEffect, useState } from 'react'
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
    add('Reports by status', data.reportsByStatus)
    add('Reports by type', data.reportsByType)
    add('Reports by category', data.reportsByCategory)
    add('Top locations', data.topLocations)
    add('Claims by status', data.claimsByStatus)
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
                <span className="eyebrow">Reports by status</span>
                <Breakdown map={data.reportsByStatus} total={data.totalReports} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Reports by type</span>
                <Breakdown map={data.reportsByType} total={data.totalReports} />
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
                <Breakdown map={data.claimsByStatus} total={data.totalClaims} />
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
  // Find the largest single-bar value across all months for scaling.
  let max = 0
  for (const m of months) {
    const lost = series[m]?.LOST || 0
    const found = series[m]?.FOUND || 0
    if (lost > max) max = lost
    if (found > max) max = found
  }
  return (
    <div className="stack-sm" style={{ marginTop: 12 }}>
      <div className="cluster" style={{ gap: 16 }}>
        <span className="small muted"><span className="bar-row__fill" style={{ display: 'inline-block', width: 12, height: 12, background: '#0a0a0a', verticalAlign: 'middle', marginRight: 6 }} />Lost</span>
        <span className="small muted"><span className="bar-row__fill" style={{ display: 'inline-block', width: 12, height: 12, background: '#7d756a', verticalAlign: 'middle', marginRight: 6 }} />Found</span>
      </div>
      {months.map((m) => {
        const lost = series[m]?.LOST || 0
        const found = series[m]?.FOUND || 0
        const lostPct = max > 0 ? Math.round((lost / max) * 100) : 0
        const foundPct = max > 0 ? Math.round((found / max) * 100) : 0
        return (
          <div key={m} className="stack-sm" style={{ marginBottom: 8 }}>
            <div className="cluster" style={{ justifyContent: 'space-between' }}>
              <span className="small">{m}</span>
              <span className="small muted">L: {lost} · F: {found}</span>
            </div>
            <div className="bar-row__track" style={{ background: '#efeae0', height: 8 }}>
              <div style={{ width: `${lostPct}%`, height: '100%', background: '#0a0a0a' }} />
            </div>
            <div className="bar-row__track" style={{ background: '#efeae0', height: 8, marginTop: 2 }}>
              <div style={{ width: `${foundPct}%`, height: '100%', background: '#7d756a' }} />
            </div>
          </div>
        )
      })}
    </div>
  )
}

function Breakdown({ map, total }) {
  const entries = Object.entries(map || {}).sort((a, b) => b[1] - a[1])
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
