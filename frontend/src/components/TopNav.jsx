import { NavLink, Link } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import NotificationBell from './NotificationBell'

export default function TopNav() {
  const { user, logout } = useAuth()
  const isAdmin = user?.role === 'ADMIN'

  return (
    <header className="topnav">
      <div className="topnav__inner">
        <Link to="/" className="wordmark">Lost &amp; Found</Link>

        <nav className="topnav__links">
          <NavLink to="/" end className={navClass}>Home</NavLink>
          <NavLink to="/browse" className={navClass}>Browse</NavLink>
          {!isAdmin && <NavLink to="/me/reports" className={navClass}>My reports</NavLink>}
          {!isAdmin && <NavLink to="/me/claims" className={navClass}>My claims</NavLink>}
          <NavLink to="/barter" className={navClass}>Barter</NavLink>
          {!isAdmin && <NavLink to="/me/barter" className={navClass}>My barter</NavLink>}
          <NavLink to="/auctions" className={navClass}>Auctions</NavLink>
          {!isAdmin && <NavLink to="/me/auctions" className={navClass}>My auctions</NavLink>}
          {!isAdmin && <NavLink to="/me/activity" className={navClass}>My Activity</NavLink>}
          {isAdmin && <NavLink to="/admin/moderation" className={navClass}>Content Moderation</NavLink>}
          {isAdmin && <NavLink to="/admin/users" className={navClass}>User Management</NavLink>}
          {isAdmin && <NavLink to="/admin/analytics" className={navClass}>Analytics</NavLink>}
          {isAdmin && <NavLink to="/admin/audit" className={navClass}>Audit log</NavLink>}
        </nav>

        <div className="topnav__user">
          {user && <NotificationBell />}
          {user && (
            <Link to="/profile" className="topnav__name topnav__name--link" title="View profile">
              {user.name}{isAdmin ? ' · Admin' : ''}
            </Link>
          )}
          <button onClick={logout} className="btn btn--ghost btn--sm">Log out</button>
        </div>
      </div>
    </header>
  )
}

function navClass({ isActive }) {
  return 'topnav__link' + (isActive ? ' topnav__link--active' : '')
}
