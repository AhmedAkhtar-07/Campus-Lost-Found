import { useState } from 'react'
import { GoogleLogin } from '@react-oauth/google'
import { useAuth } from '../context/AuthContext'

/**
 * UC-01-ext: Sign in with Google.
 *
 * Renders Google's official sign-in button (filled_black theme, pill shape so it
 * matches our rest of the design language). On success we exchange the credential
 * (an ID token) for our own JWT via /api/auth/google. First-time emails are
 * auto-provisioned as STUDENT accounts on the backend.
 *
 * The component renders nothing if VITE_GOOGLE_CLIENT_ID is unset, so the rest
 * of the app keeps working in environments where Google sign-in isn't configured.
 */
export default function GoogleSignInButton({ onSuccess, onError }) {
  const { loginWithGoogle } = useAuth()
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState(null)
  const enabled = !!import.meta.env.VITE_GOOGLE_CLIENT_ID

  if (!enabled) return null

  async function handle(credentialResponse) {
    if (!credentialResponse?.credential) {
      setErr('No Google credential returned. Try again.')
      return
    }
    setBusy(true)
    setErr(null)
    try {
      const u = await loginWithGoogle(credentialResponse.credential)
      onSuccess?.(u)
    } catch (e) {
      const msg = e.response?.data?.message || 'Google sign-in failed.'
      setErr(msg)
      onError?.(msg)
    } finally { setBusy(false) }
  }

  return (
    <div className="google-signin">
      <div className="google-signin__btn"
        style={{ opacity: busy ? 0.6 : 1, pointerEvents: busy ? 'none' : 'auto' }}>
        <GoogleLogin
          onSuccess={handle}
          onError={() => {
            const msg = "Google didn't return a credential. Try again."
            setErr(msg); onError?.(msg)
          }}
          useOneTap={false}
          theme="filled_black"
          size="large"
          shape="pill"
          text="continue_with"
          width="320"
        />
      </div>
      {err && <div className="alert" role="alert" style={{ marginTop: 12 }}>{err}</div>}
    </div>
  )
}
