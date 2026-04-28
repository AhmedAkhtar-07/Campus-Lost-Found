import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import TopNav from '../components/TopNav'
import StatusBadge from '../components/StatusBadge'
import { useAuth } from '../context/AuthContext'
import { reportsApi, prettyEnum } from '../api/reports'
import { claimsApi } from '../api/claims'
import { barterApi } from '../api/barter'
import { adminApi } from '../api/admin'
import { auctionsApi } from '../api/auctions'

function timeAgo(iso) {
  const s = Math.floor((Date.now() - new Date(iso).getTime()) / 1000)
  if (s < 60) return 'just now'
  if (s < 3600) return `${Math.floor(s / 60)}m ago`
  if (s < 86400) return `${Math.floor(s / 3600)}h ago`
  return `${Math.floor(s / 86400)}d ago`
}

export default function Home() {
  const { user } = useAuth()
  const isAdmin = user.role === 'ADMIN'

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">{isAdmin ? 'Admin dashboard' : 'Dashboard'}</span>
            <h1 className="display">
              Hello, <span className="italic-fancy">{user.name}</span>
            </h1>
            {isAdmin && (
              <p className="small muted">Showing the 5 most recent active reports, live auctions, and active barter listings.</p>
            )}
          </div>

          {isAdmin ? <AdminDashboard /> : <StudentDashboard />}
        </div>
      </main>
    </div>
  )
}

function StudentDashboard() {
  const { user } = useAuth()
  const [pendingClaims, setPendingClaims] = useState([])
  const [pendingOffers, setPendingOffers] = useState([])
  const [tradesToConfirm, setTradesToConfirm] = useState([])
  const [recentReports, setRecentReports] = useState([])
  const [recentListings, setRecentListings] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    Promise.all([
      claimsApi.incoming().catch(() => []),
      barterApi.incomingOffers().catch(() => []),
      barterApi.outgoingOffers().catch(() => []),
      barterApi.mine().catch(() => []),
      reportsApi.list({ size: 8 }).catch(() => ({ items: [] })),
      barterApi.browse({ size: 8 }).catch(() => ({ content: [] })),
    ]).then(([claims, incomingOffers, outgoingOffers, myListings, reports, listings]) => {
      if (cancelled) return
      setPendingClaims(claims.filter((c) => c.status === 'PENDING'))
      setPendingOffers(incomingOffers.filter((o) => o.status === 'PENDING'))
      // Trades to confirm: outgoing accepted offers + own listings in AGREED.
      // We don't know the per-side confirmation flag here; show as "needs check".
      const outAccepted = outgoingOffers
        .filter((o) => o.status === 'ACCEPTED' && o.listingStatus === 'AGREED')
        .map((o) => ({ id: o.listingId, title: o.listingTitle, side: 'offerer' }))
      const ownAgreed = myListings
        .filter((l) => l.status === 'AGREED')
        .map((l) => ({ id: l.id, title: l.title, side: 'owner' }))
      setTradesToConfirm([...outAccepted, ...ownAgreed])
      setRecentReports(reports.items || [])
      setRecentListings(listings.content || [])
    }).finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [])

  const { mineRecent, othersRecent } = useMemo(() => {
    const mapped = [
      ...recentReports.map((r) => ({
        kind: r.type === 'LOST' ? 'Lost' : 'Found',
        id: r.id, link: `/reports/${r.id}`,
        title: r.title, thumb: r.photoUrls?.[0], category: r.category,
        location: r.location, description: r.description, itemDate: r.itemDate,
        ownerId: r.ownerId, ownerName: r.ownerName, createdAt: r.createdAt,
      })),
      ...recentListings.map((l) => ({
        kind: 'Barter',
        id: `b${l.id}`, link: `/barter/${l.id}`,
        title: l.title, thumb: l.photoUrls?.[0], category: l.category,
        location: l.location, description: l.description, itemDate: l.createdAt,
        ownerId: l.ownerId, ownerName: l.ownerName, createdAt: l.createdAt,
      })),
    ]
    mapped.sort((a, b) => new Date(b.createdAt) - new Date(a.createdAt))
    const mine = mapped.filter((m) => m.ownerId === user.id).slice(0, 6)
    const others = mapped.filter((m) => m.ownerId !== user.id).slice(0, 6)
    return { mineRecent: mine, othersRecent: others }
  }, [recentReports, recentListings, user.id])

  const totalPending = pendingClaims.length + pendingOffers.length + tradesToConfirm.length

  if (loading) return <p className="muted italic-fancy">Loading…</p>

  return (
    <div className="stack-lg">
      {totalPending > 0 && (
        <section className="form-card">
          <span className="eyebrow">Needs your attention</span>
          <div className="stack" style={{ marginTop: 16 }}>
            {pendingClaims.map((c) => (
              <Link key={`c${c.id}`} to={`/reports/${c.reportId}`} className="match-row">
                <div style={{ flex: 1 }}>
                  <p className="match-row__title">
                    <span className="badge badge--ink" style={{ marginRight: 8 }}>Claim</span>
                    {c.claimantName} wants "{c.reportTitle}"
                  </p>
                  <p className="small muted">Review their answers and accept or reject.</p>
                </div>
                <span className="badge badge--muted">Open →</span>
              </Link>
            ))}
            {pendingOffers.map((o) => (
              <Link key={`o${o.id}`} to={`/barter/${o.listingId}`} className="match-row">
                <div style={{ flex: 1 }}>
                  <p className="match-row__title">
                    <span className="badge badge--ink" style={{ marginRight: 8 }}>Offer</span>
                    {o.offererName} offered "{o.offerTitle}"
                  </p>
                  <p className="small muted">For your listing "{o.listingTitle}".</p>
                </div>
                <span className="badge badge--muted">Open →</span>
              </Link>
            ))}
            {tradesToConfirm.map((t) => (
              <Link key={`t${t.id}-${t.side}`} to={`/barter/${t.id}`} className="match-row">
                <div style={{ flex: 1 }}>
                  <p className="match-row__title">
                    <span className="badge badge--ink" style={{ marginRight: 8 }}>Trade</span>
                    Confirm completion: "{t.title}"
                  </p>
                  <p className="small muted">
                    Once both parties confirm, the trade closes.
                  </p>
                </div>
                <span className="badge badge--muted">Open →</span>
              </Link>
            ))}
          </div>
        </section>
      )}

      <div className="home-recent-cols">
        {mineRecent.length > 0 && (
          <section className="home-recent-col">
            <div className="cluster" style={{ justifyContent: 'space-between', marginBottom: 16 }}>
              <span className="eyebrow">Your recent posts</span>
              <Link to="/me/reports" className="small">All yours →</Link>
            </div>
            <div className="report-grid report-grid--single">
              {mineRecent.map((m) => (
                <RecentCard key={m.id} item={m} />
              ))}
            </div>
          </section>
        )}

        <section className="home-recent-col">
          <div className="cluster" style={{ justifyContent: 'space-between', marginBottom: 16 }}>
            <span className="eyebrow">Recent on campus</span>
            <Link to="/browse" className="small">All items →</Link>
          </div>

          {othersRecent.length === 0 ? (
            <div className="form-card">
              <p className="muted">
                Nothing from others yet. Post a <Link to="/reports/new?type=LOST">lost</Link> or{' '}
                <Link to="/reports/new?type=FOUND">found</Link> report, or list something
                for <Link to="/barter/new">barter</Link>.
              </p>
            </div>
          ) : (
            <div className="report-grid report-grid--single">
              {othersRecent.map((m) => (
                <RecentCard key={m.id} item={m} />
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  )
}

function RecentCard({ item: m }) {
  const dateLabel = m.itemDate ? new Date(m.itemDate).toLocaleString() : timeAgo(m.createdAt)
  return (
    <Link to={m.link} className="report-card">
      {m.thumb && (
        <div className="report-card__thumb">
          <img src={m.thumb} alt="" />
        </div>
      )}
      <div className="report-card__body">
        <div className="report-card__head">
          <StatusBadge
            value={m.kind === 'Lost' ? 'LOST' : m.kind === 'Found' ? 'FOUND' : 'AGREED'}
            label={m.kind}
          />
          <span className="report-card__date">{dateLabel}</span>
        </div>
        <h3 className="report-card__title">{m.title}</h3>
        <p className="report-card__meta">
          <strong>{prettyEnum(m.category)}</strong>{m.location ? ` · ${m.location}` : ''}
        </p>
        {m.description && <p className="report-card__desc">{m.description}</p>}
        <p className="report-card__by">Posted by {m.ownerName}</p>
      </div>
    </Link>
  )
}

function AdminDashboard() {
  const [recentReports, setRecentReports] = useState([])
  const [recentAuctions, setRecentAuctions] = useState([])
  const [recentBarters, setRecentBarters] = useState([])
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let cancelled = false
    Promise.all([
      adminApi.listReports({ size: 5, status: 'ACTIVE' }).catch(() => ({ items: [] })),
      auctionsApi.browse({ size: 5 }).catch(() => ({ content: [], items: [] })),
      barterApi.browse({ size: 5 }).catch(() => ({ content: [] })),
    ]).then(([r, au, b]) => {
      if (cancelled) return
      setRecentReports(r.items || r.content || [])
      setRecentAuctions(au.items || au.content || [])
      setRecentBarters(b.items || b.content || [])
    }).finally(() => { if (!cancelled) setLoading(false) })
    return () => { cancelled = true }
  }, [])

  if (loading) return <p className="muted italic-fancy">Loading…</p>

  return (
    <div className="stack-lg">
      <section className="form-card">
        <div className="cluster" style={{ justifyContent: 'space-between' }}>
          <span className="eyebrow">Recent reports · active only</span>
          <Link to="/admin/moderation" className="small muted">View all →</Link>
        </div>
        <RecentList
          items={recentReports}
          empty="No reports yet."
          render={(r) => ({
            link: `/reports/${r.id}`,
            title: r.title,
            meta: `${r.type} · ${prettyEnum(r.category)} · by ${r.ownerName}`,
            status: r.status,
            when: r.createdAt,
          })}
        />
      </section>

      <section className="form-card">
        <div className="cluster" style={{ justifyContent: 'space-between' }}>
          <span className="eyebrow">Recent auctions · live only</span>
          <Link to="/auctions" className="small muted">View all →</Link>
        </div>
        <RecentList
          items={recentAuctions}
          empty="No auctions yet."
          render={(a) => ({
            link: `/auctions/${a.id}`,
            title: a.reportTitle || a.title || `Auction #${a.id}`,
            meta: `Start PKR ${a.startingPrice} · Current PKR ${a.currentBid ?? a.startingPrice}`,
            status: a.status,
            when: a.startsAt,
          })}
        />
      </section>

      <section className="form-card">
        <div className="cluster" style={{ justifyContent: 'space-between' }}>
          <span className="eyebrow">Recent barter listings · active only</span>
          <Link to="/barter" className="small muted">View all →</Link>
        </div>
        <RecentList
          items={recentBarters}
          empty="No barter listings yet."
          render={(b) => ({
            link: `/barter/${b.id}`,
            title: b.title,
            meta: `${prettyEnum(b.category)} · by ${b.ownerName}`,
            status: b.status,
            when: b.createdAt,
          })}
        />
      </section>

    </div>
  )
}

function RecentList({ items, empty, render }) {
  if (!items || items.length === 0) {
    return <p className="muted small" style={{ marginTop: 12 }}>{empty}</p>
  }
  return (
    <div className="stack" style={{ marginTop: 12 }}>
      {items.map((x, i) => {
        const r = render(x)
        return (
          <Link key={r.link + i} to={r.link} className="match-row">
            <div style={{ flex: 1 }}>
              <p className="match-row__title">{r.title}</p>
              <p className="small muted">{r.meta}</p>
            </div>
            <div className="cluster" style={{ gap: 8 }}>
              {r.status && <span className="tag">{r.status}</span>}
              <span className="small muted">{timeAgo(r.when)}</span>
            </div>
          </Link>
        )
      })}
    </div>
  )
}

