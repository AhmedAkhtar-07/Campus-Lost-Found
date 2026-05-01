import { useState, useRef, useEffect } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { authApi } from '../api/auth'
import PasswordInput from '../components/PasswordInput'

const EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/

export default function ForgotPassword() {
  const navigate = useNavigate()
  const [step, setStep] = useState('email') // 'email' | 'code' | 'password' | 'done'
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [cooldown, setCooldown] = useState(0)
  const cooldownTimer = useRef(null)

  useEffect(() => () => {
    if (cooldownTimer.current) clearInterval(cooldownTimer.current)
  }, [])

  function startCooldown(seconds = 60) {
    setCooldown(seconds)
    if (cooldownTimer.current) clearInterval(cooldownTimer.current)
    cooldownTimer.current = setInterval(() => {
      setCooldown((c) => {
        if (c <= 1) { clearInterval(cooldownTimer.current); return 0 }
        return c - 1
      })
    }, 1000)
  }

  async function submitEmail(e) {
    e.preventDefault()
    setError(null)
    const trimmed = email.trim()
    if (!EMAIL_RE.test(trimmed)) {
      setError('Enter a valid e-mail like name@example.com.')
      return
    }
    setSubmitting(true)
    try {
      await authApi.forgotPassword(trimmed)
      setEmail(trimmed)
      setStep('code')
      startCooldown(60)
    } catch (err) {
      setError(err.response?.data?.message || 'Could not send code. Try again.')
    } finally {
      setSubmitting(false)
    }
  }

  async function submitCode(e) {
    e.preventDefault()
    setError(null)
    if (!/^\d{6}$/.test(code)) {
      setError('Enter the 6-digit code from your e-mail.')
      return
    }
    setSubmitting(true)
    try {
      await authApi.verifyResetCode(email, code)
      setStep('password')
    } catch (err) {
      setError(err.response?.data?.message || 'Invalid or expired code.')
    } finally {
      setSubmitting(false)
    }
  }

  async function resendCode() {
    if (cooldown > 0 || submitting) return
    setError(null)
    setSubmitting(true)
    try {
      await authApi.forgotPassword(email)
      startCooldown(60)
    } catch (err) {
      setError(err.response?.data?.message || 'Could not resend code.')
    } finally {
      setSubmitting(false)
    }
  }

  async function submitNewPassword(e) {
    e.preventDefault()
    setError(null)
    if (password.length < 6) {
      setError('Password must be at least 6 characters.')
      return
    }
    if (password !== confirm) {
      setError("Passwords don't match.")
      return
    }
    setSubmitting(true)
    try {
      await authApi.resetPassword(email, code, password)
      setStep('done')
    } catch (err) {
      setError(err.response?.data?.message || 'Could not reset password.')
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
        <div className="auth-card">
          <div className="stack-lg">
            <div className="stack-sm">
              <span className="eyebrow">Reset password</span>
              {step === 'email' && (
                <h1 className="display">
                  Forgot your <span className="italic-fancy">password</span>?
                </h1>
              )}
              {step === 'code' && (
                <h1 className="display">
                  Check your <span className="italic-fancy">inbox</span>
                </h1>
              )}
              {step === 'password' && (
                <h1 className="display">
                  Choose a <span className="italic-fancy">new</span> password
                </h1>
              )}
              {step === 'done' && (
                <h1 className="display">
                  All <span className="italic-fancy">set</span>.
                </h1>
              )}
            </div>

            {step === 'email' && (
              <form onSubmit={submitEmail} className="stack" noValidate>
                <p className="muted">
                  Enter the e-mail you registered with. We'll send a 6-digit code if an account exists.
                </p>
                <div className="field">
                  <label htmlFor="email" className="sr-only">Email</label>
                  <input
                    id="email"
                    type="email"
                    className="input input--underline"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="name@example.com"
                    autoComplete="email"
                    autoFocus
                  />
                </div>
                {error && <div className="alert" role="alert">{error}</div>}
                <button type="submit" className="btn btn--pill btn--block" disabled={submitting}>
                  {submitting ? 'Sending…' : 'Send code'}
                </button>
                <div className="auth-footlinks">
                  <Link to="/login">Back to sign in</Link>
                </div>
              </form>
            )}

            {step === 'code' && (
              <form onSubmit={submitCode} className="stack" noValidate>
                <p className="muted">
                  We've sent a 6-digit code to <strong>{email}</strong>. It expires in 10 minutes.
                </p>
                <div className="field">
                  <label htmlFor="code" className="sr-only">Code</label>
                  <input
                    id="code"
                    inputMode="numeric"
                    pattern="\d{6}"
                    maxLength={6}
                    autoComplete="one-time-code"
                    className="input input--underline"
                    value={code}
                    onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                    placeholder="6-digit code"
                    style={{ letterSpacing: '0.5em', textAlign: 'center', fontSize: '1.5rem' }}
                    autoFocus
                  />
                </div>
                {error && <div className="alert" role="alert">{error}</div>}
                <button type="submit" className="btn btn--pill btn--block" disabled={submitting || code.length !== 6}>
                  {submitting ? 'Verifying…' : 'Verify code'}
                </button>
                <div className="auth-footlinks">
                  <button
                    type="button"
                    onClick={resendCode}
                    disabled={cooldown > 0 || submitting}
                    className="muted-link"
                    style={{ background: 'none', border: 'none', cursor: cooldown > 0 ? 'not-allowed' : 'pointer', padding: 0 }}
                  >
                    {cooldown > 0 ? `Resend in ${cooldown}s` : 'Resend code'}
                  </button>
                  <button
                    type="button"
                    onClick={() => { setStep('email'); setCode(''); setError(null) }}
                    className="muted-link"
                    style={{ background: 'none', border: 'none', cursor: 'pointer', padding: 0 }}
                  >
                    Use a different e-mail
                  </button>
                </div>
              </form>
            )}

            {step === 'password' && (
              <form onSubmit={submitNewPassword} className="stack" noValidate>
                <p className="muted">
                  Pick a new password for <strong>{email}</strong>. Existing sessions will be signed out.
                </p>
                <div className="field">
                  <label htmlFor="newpw" className="sr-only">New password</label>
                  <PasswordInput
                    id="newpw"
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    autoComplete="new-password"
                    placeholder="New password (min. 6 characters)"
                  />
                </div>
                <div className="field">
                  <label htmlFor="confirmpw" className="sr-only">Confirm password</label>
                  <PasswordInput
                    id="confirmpw"
                    value={confirm}
                    onChange={(e) => setConfirm(e.target.value)}
                    autoComplete="new-password"
                    placeholder="Confirm password"
                  />
                </div>
                {error && <div className="alert" role="alert">{error}</div>}
                <button type="submit" className="btn btn--pill btn--block" disabled={submitting}>
                  {submitting ? 'Saving…' : 'Reset password'}
                </button>
              </form>
            )}

            {step === 'done' && (
              <div className="stack">
                <p className="muted">
                  Your password has been reset. You can sign in with your new password now.
                </p>
                <button
                  type="button"
                  className="btn btn--pill btn--block"
                  onClick={() => navigate('/login', { replace: true })}
                >
                  Go to sign in
                </button>
              </div>
            )}
          </div>
        </div>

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
