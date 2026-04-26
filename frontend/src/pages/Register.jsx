import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import PasswordInput from '../components/PasswordInput'

export default function Register() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', password: '' })
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      await register(form.name.trim(), form.email.trim(), form.password)
      navigate('/', { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Registration failed.')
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
              <span className="eyebrow">Create account</span>
              <h1 className="display">
                Join the <span className="italic-fancy">community</span>
              </h1>
            </div>

            <div className="stack">
              <div className="field">
                <label htmlFor="name" className="sr-only">Full name</label>
                <input
                  id="name"
                  type="text"
                  className="input input--underline"
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  required
                  minLength={2}
                  maxLength={120}
                  autoComplete="name"
                  placeholder="Your name"
                />
              </div>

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
                  pattern="^[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}$"
                  title="Enter a valid email like name@example.com"
                />
              </div>

              <div className="field">
                <label htmlFor="password" className="sr-only">Password</label>
                <PasswordInput
                  id="password"
                  value={form.password}
                  onChange={(e) => setForm({ ...form, password: e.target.value })}
                  required
                  minLength={6}
                  autoComplete="new-password"
                  placeholder="Password (min. 6 characters)"
                />
              </div>

              {error && <div className="alert" role="alert">{error}</div>}

              <button type="submit" className="btn btn--pill btn--block" disabled={submitting}>
                {submitting ? 'Creating…' : 'Create account'}
              </button>
            </div>

            <div className="auth-footlinks">
              <Link to="/login">Already have an account? Sign in</Link>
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
