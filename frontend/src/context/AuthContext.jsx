import { createContext, useContext, useEffect, useState } from 'react'
import { authApi } from '../api/auth'
import { getToken, setToken } from '../api/client'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)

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
    <AuthContext.Provider value={{ user, loading, login, register, logout, updateProfile }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth() {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>')
  return ctx
}
