import { useEffect, useState } from 'react'
import {
  CartesianGrid, Legend, Line, LineChart,
  ResponsiveContainer, Tooltip, XAxis, YAxis,
} from 'recharts'
import jsPDF from 'jspdf'
import autoTable from 'jspdf-autotable'
import TopNav from '../../components/TopNav'
import { adminApi } from '../../api/admin'
import { ITEM_CATEGORIES, prettyEnum } from '../../api/reports'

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
      const f = parseISODate(from)
      const t = parseISODate(to)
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
    // The native date picker already enforces min/max + format, but we still guard
    // against (a) the user clearing both inputs and (b) inverted ranges.
    const f = parseISODate(from)
    const t = parseISODate(to)
    if (!from && !to) {
      setErr('Pick at least one date, or choose a preset range above.')
      return
    }
    if (f && t && t.getTime() < f.getTime()) {
      setErr(`"To" date can't be before "From" date.`)
      return
    }
    setErr(null)
    load()
  }

  // YYYY-MM-DD bounds for the native picker — same window the report-date input uses.
  const minDate = '1992-01-01'
  const maxDate = (() => {
    const d = new Date()
    const pad = (n) => String(n).padStart(2, '0')
    return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
  })()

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
    add('Claims by status', claimBuckets(data))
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

  // UC-21: PDF export of the dashboard. Uses jsPDF + autoTable so the layout
  // mirrors the on-screen breakdowns (header, totals strip, then one section per chart).
  function exportPdf() {
    if (!data) return
    const doc = new jsPDF({ unit: 'pt', format: 'a4' })
    const today = new Date().toISOString().slice(0, 10)
    doc.setFontSize(18); doc.text('Lost & Found — Analytics report', 40, 50)
    doc.setFontSize(10); doc.setTextColor(120)
    doc.text(`Generated ${today} · ${rangeLabels[range]}`, 40, 68)
    if (locationFilter) doc.text(`Location filter: ${locationFilter}`, 40, 82)
    if (userStatusFilter) doc.text(`User status: ${userStatusFilter}`, 40, 96)

    let y = 120
    autoTable(doc, {
      startY: y,
      head: [['Metric', 'Count']],
      body: [
        ['Total users', data.totalUsers],
        ['Active users', data.activeUsers],
        ['Blocked users', data.blockedUsers],
        ['Total reports', data.totalReports],
        ['Total claims', data.totalClaims],
        ['Total auctions', data.totalAuctions],
        ['Total barter listings', data.totalBarters],
        ['Payment volume (PKR)', Number(data.totalPaymentVolumePkr || 0)],
      ],
      theme: 'grid',
      styles: { fontSize: 9 },
      headStyles: { fillColor: [10, 10, 10] },
    })

    const writeMap = (title, m) => {
      const entries = Object.entries(m || {})
      if (entries.length === 0) return
      autoTable(doc, {
        startY: doc.lastAutoTable.finalY + 24,
        head: [[title, 'Count']],
        body: entries.map(([k, v]) => [k, Number(v || 0)]),
        theme: 'striped',
        styles: { fontSize: 9 },
        headStyles: { fillColor: [10, 10, 10] },
      })
    }
    writeMap('Reports overview', data.reportsOverview)
    writeMap('Reports by category', fillCategories(data.reportsByCategory))
    writeMap('Top locations', data.topLocations)
    writeMap('Claims by status', claimBuckets(data))

    if (data.reportsOverTime) {
      const rows = []
      Object.entries(data.reportsOverTime).forEach(([bucket, by]) => {
        rows.push([bucket, Number(by?.LOST || 0), Number(by?.FOUND || 0)])
      })
      if (rows.length > 0) {
        autoTable(doc, {
          startY: doc.lastAutoTable.finalY + 24,
          head: [['Period', 'Lost', 'Found']],
          body: rows,
          theme: 'striped',
          styles: { fontSize: 9 },
          headStyles: { fillColor: [10, 10, 10] },
        })
      }
    }

    doc.save(`analytics-${today}.pdf`)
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
                    <label className="small muted">From</label>
                    <input type="date" className="input"
                      min={minDate} max={maxDate}
                      value={from} onChange={(e) => setFrom(e.target.value)} />
                  </div>
                  <div className="field">
                    <label className="small muted">To</label>
                    <input type="date" className="input"
                      min={from || minDate} max={maxDate}
                      value={to} onChange={(e) => setTo(e.target.value)} />
                  </div>
                  <button type="submit" className="btn btn--sm">Apply</button>
                </form>
              )}
              <div className="cluster" style={{ marginLeft: 'auto', gap: 'var(--s-2)' }}>
                <button type="button" className="btn btn--ghost btn--sm" onClick={exportCsv} disabled={!data}>
                  Export CSV
                </button>
                <button type="button" className="btn btn--sm" onClick={exportPdf} disabled={!data}>
                  Export PDF
                </button>
              </div>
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
                <Breakdown
                  map={fillCategories(data.reportsByCategory)}
                  total={data.totalReports}
                  preserveOrder
                />
              </section>

              <section className="form-card">
                <span className="eyebrow">Most common locations</span>
                <Breakdown map={data.topLocations} total={data.totalReports} />
              </section>

              <section className="form-card">
                <span className="eyebrow">Claims by status</span>
                <p className="small muted" style={{ marginTop: 4 }}>
                  Claims Created vs Accepted vs Rejected.
                </p>
                <Breakdown
                  map={claimBuckets(data)}
                  total={data.totalClaims}
                  preserveOrder
                />
              </section>

            </>
          )}
        </div>
      </main>
    </div>
  )
}

// Parse the native date input value (YYYY-MM-DD) → Date in local time.
function parseISODate(s) {
  if (!s) return null
  const m = s.match(/^(\d{4})-(\d{2})-(\d{2})$/)
  if (!m) return null
  const [_, yyyy, mm, dd] = m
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
  const buckets = Object.keys(series || {}).sort()
  if (buckets.length === 0) {
    return <p className="muted small" style={{ marginTop: 8 }}>No data in this range yet.</p>
  }
  // Backend may bucket daily ("YYYY-MM-DD") or monthly ("YYYY-MM") depending on the
  // picked range. The label format follows the bucket length.
  const isDaily = buckets[0].length === 10
  const data = buckets.map((b) => ({
    bucket: b,
    label: prettyBucket(b, isDaily),
    Lost: series[b]?.LOST || 0,
    Found: series[b]?.FOUND || 0,
  }))
  // Long ranges get sparser tick labels so the X-axis doesn't overlap.
  const tickInterval = isDaily && data.length > 14
    ? Math.ceil(data.length / 7)
    : 0

  return (
    <div style={{ width: '100%', height: 320, marginTop: 12 }}>
      <ResponsiveContainer width="100%" height="100%">
        <LineChart data={data} margin={{ top: 10, right: 24, left: 0, bottom: 16 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#efeae0" />
          <XAxis dataKey="label" stroke="#7d756a" tick={{ fontSize: 12 }}
            interval={tickInterval} angle={isDaily && data.length > 8 ? -25 : 0}
            textAnchor={isDaily && data.length > 8 ? 'end' : 'middle'} height={isDaily ? 50 : 30} />
          <YAxis allowDecimals={false} stroke="#7d756a" tick={{ fontSize: 12 }} />
          <Tooltip
            formatter={(value, name) => [value, name]}
            labelFormatter={(label) => label}
            contentStyle={{ background: '#fff', border: '1px solid #efeae0', fontSize: 12 }} />
          <Legend />
          <Line type="monotone" dataKey="Lost"  stroke="#0a0a0a" strokeWidth={2} dot={{ r: 3 }} activeDot={{ r: 6 }} />
          <Line type="monotone" dataKey="Found" stroke="#7d756a" strokeWidth={2} dot={{ r: 3 }} activeDot={{ r: 6 }} />
        </LineChart>
      </ResponsiveContainer>
    </div>
  )
}

// "2026-05-09" → "9 May", "2026-05" → "May 2026"
function prettyBucket(b, isDaily) {
  if (isDaily) {
    const [y, m, d] = b.split('-')
    const dt = new Date(Number(y), Number(m) - 1, Number(d))
    return dt.toLocaleDateString(undefined, { day: 'numeric', month: 'short' })
  }
  const [y, m] = b.split('-')
  const dt = new Date(Number(y), Number(m) - 1, 1)
  return dt.toLocaleDateString(undefined, { month: 'short', year: 'numeric' })
}

// UC-21: Claims chart shows Created (total) vs Accepted vs Rejected only.
// Withdrawn / pending are deliberately excluded from this view.
function claimBuckets(data) {
  if (!data) return {}
  const by = data.claimsByStatus || {}
  const out = {}
  out['Claims Created'] = Number(data.totalClaims || 0)
  out['Accepted'] = Number(by.ACCEPTED || 0)
  out['Rejected'] = Number(by.REJECTED || 0)
  return out
}

// Reports by category: pre-seed every ItemCategory with 0 so the chart shows
// the full vocabulary even when nothing has been reported in that category yet.
function fillCategories(raw) {
  const out = {}
  for (const c of ITEM_CATEGORIES) out[prettyEnum(c)] = 0
  for (const [k, v] of Object.entries(raw || {})) {
    out[prettyEnum(k)] = Number(v || 0)
  }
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
