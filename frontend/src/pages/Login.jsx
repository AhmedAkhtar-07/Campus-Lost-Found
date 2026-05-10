import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import PasswordInput from '../components/PasswordInput'
import GoogleSignInButton from '../components/GoogleSignInButton'

const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/

function validate(form) {
  const errs = {}
  const email = form.email.trim()
  if (!email) errs.email = 'Please enter your e-mail.'
  else if (!EMAIL_RE.test(email)) errs.email = 'Enter a valid e-mail like name@example.com.'
  if (!form.password) errs.password = 'Please enter your password.'
  return errs
}

export default function Login() {
  const { login } = useAuth()
  const navigate = useNavigate()
  const [search] = useSearchParams()
  const idleNotice = search.get('reason') === 'idle'
  const [form, setForm] = useState({ email: '', password: '' })
  const [errors, setErrors] = useState({})
  const [touched, setTouched] = useState({})
  const [serverError, setServerError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

  function set(key, value) {
    setForm((f) => ({ ...f, [key]: value }))
    if (touched[key]) {
      setErrors(validate({ ...form, [key]: value }))
    }
  }
  function blur(key) {
    setTouched((t) => ({ ...t, [key]: true }))
    setErrors(validate(form))
  }

  async function onSubmit(e) {
    e.preventDefault()
    setServerError(null)
    const errs = validate(form)
    setErrors(errs)
    setTouched({ email: true, password: true })
    if (Object.keys(errs).length > 0) return

    setSubmitting(true)
    try {
      await login(form.email.trim(), form.password)
      navigate('/', { replace: true })
    } catch (err) {
      setServerError(err.response?.data?.message || 'Login failed.')
    } finally {
      setSubmitting(false)
    }
  }

  const showErr = (k) => touched[k] && errors[k]

  return (
    <div className="auth-shell">
      <header className="auth-shell__header">
        <Link to="/" className="wordmark">Lost &amp; Found</Link>
      </header>

      <div className="auth-shell__body">
        <form onSubmit={onSubmit} className="auth-card" noValidate>
          <div className="stack-lg">
            <div className="stack-sm">
              <span className="eyebrow">Sign in</span>
              <h1 className="display">
                Welcome <span className="italic-fancy">back</span>
              </h1>
            </div>

            <div className="stack">
              <GoogleSignInButton onSuccess={() => navigate('/', { replace: true })} />
              {import.meta.env.VITE_GOOGLE_CLIENT_ID && (
                <div className="auth-divider">
                  <span>or sign in with email</span>
                </div>
              )}
              <div className="field">
                <label htmlFor="email" className="sr-only">Email</label>
                <input
                  id="email"
                  type="email"
                  className={`input input--underline${showErr('email') ? ' input--invalid' : ''}`}
                  value={form.email}
                  onChange={(e) => set('email', e.target.value)}
                  onBlur={() => blur('email')}
                  autoComplete="email"
                  placeholder="Enter your e-mail"
                  aria-invalid={!!showErr('email')}
                />
                {showErr('email') && <span className="field-error">{errors.email}</span>}
              </div>

              <div className="field">
                <label htmlFor="password" className="sr-only">Password</label>
                <PasswordInput
                  id="password"
                  value={form.password}
                  onChange={(e) => set('password', e.target.value)}
                  onBlur={() => blur('password')}
                  autoComplete="current-password"
                  placeholder="Password"
                  className={showErr('password') ? 'input--invalid' : undefined}
                  aria-invalid={!!showErr('password')}
                />
                {showErr('password') && <span className="field-error">{errors.password}</span>}
              </div>

              {idleNotice && !serverError && (
                <div className="alert alert--outline" role="status">
                  Signed out after 30 minutes of inactivity. Please sign in again.
                </div>
              )}
              {serverError && <div className="alert" role="alert">{serverError}</div>}

              <button type="submit" className="btn btn--pill btn--block" disabled={submitting}>
                {submitting ? 'Signing in…' : 'Log in'}
              </button>
            </div>

            <div className="auth-footlinks">
              <Link to="/register">Create an account</Link>
              <Link to="/forgot-password" className="muted-link">
                Forgot your password?
              </Link>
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
