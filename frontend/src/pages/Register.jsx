import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext'
import PasswordInput from '../components/PasswordInput'
import GoogleSignInButton from '../components/GoogleSignInButton'

const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/

function validate(form) {
  const errs = {}
  const name = form.name.trim()
  if (!name) errs.name = 'Please enter your name.'
  else if (name.length < 2) errs.name = 'Name must be at least 2 characters.'
  else if (!/^[A-Za-z]/.test(name)) errs.name = 'Name must start with a letter.'
  else if (!/^[A-Za-z][A-Za-z0-9 '.\-]*$/.test(name)) errs.name = 'Name can only contain letters, spaces, apostrophes, dots and hyphens.'

  const email = form.email.trim()
  if (!email) errs.email = 'Please enter your e-mail.'
  else if (!EMAIL_RE.test(email)) errs.email = 'Enter a valid e-mail like name@example.com.'

  if (!form.password) errs.password = 'Please choose a password.'
  else if (form.password.length < 6) errs.password = 'Password must be at least 6 characters.'

  return errs
}

export default function Register() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ name: '', email: '', password: '' })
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
    setTouched({ name: true, email: true, password: true })
    if (Object.keys(errs).length > 0) return

    setSubmitting(true)
    try {
      await register(form.name.trim(), form.email.trim(), form.password)
      navigate('/', { replace: true })
    } catch (err) {
      setServerError(err.response?.data?.message || 'Registration failed.')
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
              <span className="eyebrow">Create account</span>
              <h1 className="display">
                Join the <span className="italic-fancy">community</span>
              </h1>
            </div>

            <div className="stack">
              <GoogleSignInButton onSuccess={() => navigate('/', { replace: true })} />
              {import.meta.env.VITE_GOOGLE_CLIENT_ID && (
                <div className="auth-divider">
                  <span>or sign up with email</span>
                </div>
              )}
              <div className="field">
                <label htmlFor="name" className="sr-only">Full name</label>
                <input
                  id="name"
                  type="text"
                  className={`input input--underline${showErr('name') ? ' input--invalid' : ''}`}
                  value={form.name}
                  onChange={(e) => set('name', e.target.value)}
                  onBlur={() => blur('name')}
                  maxLength={120}
                  autoComplete="name"
                  placeholder="Your name"
                  aria-invalid={!!showErr('name')}
                />
                {showErr('name') && <span className="field-error">{errors.name}</span>}
              </div>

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
                  autoComplete="new-password"
                  placeholder="Password (min. 6 characters)"
                  className={showErr('password') ? 'input--invalid' : undefined}
                  aria-invalid={!!showErr('password')}
                />
                {showErr('password') && <span className="field-error">{errors.password}</span>}
              </div>

              {serverError && <div className="alert" role="alert">{serverError}</div>}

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
