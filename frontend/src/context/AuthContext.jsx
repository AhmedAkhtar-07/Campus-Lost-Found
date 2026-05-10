import { createContext, useContext, useEffect, useRef, useState } from 'react'
import { authApi } from '../api/auth'
import { getToken, setToken } from '../api/client'

const AuthContext = createContext(null)

// NFR-9: terminate session after 30 min of inactivity (sliding window).
const IDLE_TIMEOUT_MS = 30 * 60 * 1000
const ACTIVITY_EVENTS = ['mousedown', 'keydown', 'scroll', 'touchstart']

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const idleTimerRef = useRef(null)

  useEffect(() => {
    const token = getToken()
    if (!token) {
      setLoading(false)
      return
    }
    authApi.me()
      .then(setUser)
      .catch(() => setToken(null))
      .finally(() => setLoading(false))
  }, [])

  // NFR-9: idle-timeout watchdog. Only armed when there's a logged-in user.
  useEffect(() => {
    if (!user) return
    function onIdle() {
      // Wipe the token so any subsequent navigation hits RequireAuth and bounces to /login.
      setToken(null)
      setUser(null)
      if (window.location.pathname !== '/login') {
        window.location.href = '/login?reason=idle'
      }
    }
    function arm() {
      if (idleTimerRef.current) clearTimeout(idleTimerRef.current)
      idleTimerRef.current = setTimeout(onIdle, IDLE_TIMEOUT_MS)
    }
    arm()
    ACTIVITY_EVENTS.forEach((e) => window.addEventListener(e, arm, { passive: true }))
    return () => {
      if (idleTimerRef.current) clearTimeout(idleTimerRef.current)
      ACTIVITY_EVENTS.forEach((e) => window.removeEventListener(e, arm))
    }
  }, [user])

  async function login(email, password) {
    const res = await authApi.login({ email, password })
    setToken(res.accessToken)
    setUser(res.user)
    return res.user
  }

  async function register(name, email, password) {
    const res = await authApi.register({ name, email, password })
    setToken(res.accessToken)
    setUser(res.user)
    return res.user
  }

  async function loginWithGoogle(idToken) {
    const res = await authApi.google(idToken)
    setToken(res.accessToken)
    setUser(res.user)
    return res.user
  }

  async function logout() {
    try { await authApi.logout() } catch { /* ignore */ }
    setToken(null)
    setUser(null)
  }

  async function updateProfile({ name }) {
    const updated = await authApi.updateMe({ name })
    setUser(updated)
    return updated
  }

  return (
    <AuthContext.Provider value={{ user, loading, login, register, loginWithGoogle, logout, updateProfile }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
