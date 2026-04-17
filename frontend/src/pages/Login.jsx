import { useState } from 'react'
import { Link, useNavigate, useLocation } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import PasswordInput from '../components/PasswordInput'

export default function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ email: '', password: '' })
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await login(form.email.trim(), form.password)
      const redirectTo = location.state?.from?.pathname || '/'
      navigate(redirectTo, { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Login failed.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <div className="auth-shell">
      <header className="auth-shell__header">
        <Link to="/" className="wordmark">Lost &amp; Found</Link>
      </header>

      <div className="auth-shell__body">
        <form onSubmit={onSubmit} className="auth-card">
          <div className="stack-lg">
            <div className="stack-sm">
              <span className="eyebrow">Sign in</span>
              <h1 className="display">
                Welcome <span className="italic-fancy">back</span>
              </h1>
            </div>

            <div className="stack">
              <div className="field">
                <label htmlFor="email" className="sr-only">Email</label>
                <input
                  id="email"
                  type="email"
                  className="input input--underline"
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  required
                  autoComplete="email"
                  placeholder="Enter your e-mail"
                />
              </div>

              <div className="field">
                <label htmlFor="password" className="sr-only">Password</label>
                <PasswordInput
                  id="password"
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  required
                  autoComplete="current-password"
                  placeholder="Password"
                />
              </div>

              {error && <div className="alert" role="alert">{error}</div>}

              <button type="submit" className="btn btn--pill btn--block" disabled={submitting}>
                {submitting ? 'Signing in…' : 'Log in'}
              </button>
            </div>

            <div className="auth-footlinks">
              <Link to="/register">Create an account</Link>
              <a href="#" onClick={(e) => e.preventDefault()} className="muted-link">
                Forgot your password?
              </a>
            </div>
          </div>
        </form>

        <aside className="auth-pillars">
          <h2 className="auth-pillars__title">
            One campus, <span className="italic-fancy">found</span>.
          </h2>
          <ul className="auth-pillars__list">
            <li>Lost &amp; Found</li>
            <li>Barter</li>
            <li>Auctions</li>
          </ul>
        </aside>
      </div>
    </div>
  )
}
