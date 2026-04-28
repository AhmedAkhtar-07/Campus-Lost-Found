import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import TopNav from '../components/TopNav'
import { useAuth } from '../context/AuthContext'

function fmtDate(iso) {
  if (!iso) return '—'
  try {
    return new Date(iso).toLocaleDateString(undefined, {
      year: 'numeric', month: 'long', day: 'numeric',
    })
  } catch {
    return '—'
  }
}

export default function Profile() {
  const { user, updateProfile } = useAuth()
  const navigate = useNavigate()
  const [editing, setEditing] = useState(false)
  const [name, setName] = useState(user?.name || '')
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)

  if (!user) return null

  async function onSave(e) {
    e.preventDefault()
    setError(null)
    const trimmed = name.trim()
    if (trimmed.length < 2) {
      setError('Name must be at least 2 characters.')
      return
    }
    if (!/^[A-Za-z]/.test(trimmed)) {
      setError('Name must start with a letter.')
      return
    }
    if (!/^[A-Za-z][A-Za-z0-9 '.\-]*$/.test(trimmed)) {
      setError("Name can only contain letters, spaces, apostrophes, dots and hyphens.")
      return
    }
    setSaving(true)
    try {
      await updateProfile({ name: trimmed })
      setEditing(false)
      setSaved(true)
      setTimeout(() => setSaved(false), 2000)
    } catch (err) {
      setError(err.response?.data?.message || 'Could not save profile.')
    } finally {
      setSaving(false)
    }
  }

  function onCancel() {
    setName(user.name)
    setError(null)
    setEditing(false)
  }

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <button
              type="button"
              className="back-link"
              onClick={() => navigate(-1)}
              style={{ background: 'transparent', border: 0, padding: 0, cursor: 'pointer' }}
            >
              ← Back
            </button>
            <span className="eyebrow">Account</span>
            <h1 className="display">
              Your <span className="italic-fancy">profile</span>
            </h1>
            <p className="muted">Manage how others see you on Lost &amp; Found.</p>
          </div>

          <div className="form-card">
            {!editing ? (
              <>
                <dl className="kv">
                  <dt>Name</dt><dd>{user.name}</dd>
                  <dt>Email</dt><dd>{user.email}</dd>
                  <dt>Role</dt>
                  <dd>
                    <span className="badge badge--ink">{user.role}</span>
                  </dd>
                  <dt>Status</dt>
                  <dd>
                    <span className={`badge ${user.accountStatus === 'ACTIVE' ? 'badge--success' : 'badge--danger'}`}>
                      {user.accountStatus}
                    </span>
                  </dd>
                  {user.joinDate && (
                    <>
                      <dt>Member since</dt>
                      <dd>{fmtDate(user.joinDate)}</dd>
                    </>
                  )}
                </dl>

                <hr className="divider divider--faint" />

                <div className="cluster" style={{ justifyContent: 'flex-end' }}>
                  {saved && <span className="small muted">Saved.</span>}
                  <button type="button" className="btn btn--pill" onClick={() => setEditing(true)}>
                    Edit profile
                  </button>
                </div>
              </>
            ) : (
              <form onSubmit={onSave} noValidate>
                <div className="stack">
                  <div className="field">
                    <label htmlFor="name">Display name</label>
                    <input
                      id="name"
                      type="text"
                      className={`input${error ? ' input--invalid' : ''}`}
                      value={name}
                      onChange={(e) => setName(e.target.value)}
                      maxLength={120}
                      autoFocus
                    />
                    {error && <span className="field-error">{error}</span>}
                  </div>

                  <div className="field">
                    <label>Email</label>
                    <input className="input" value={user.email} disabled readOnly />
                    <span className="small muted">Email is fixed — contact an admin to change it.</span>
                  </div>

                  <div className="cluster" style={{ justifyContent: 'flex-end' }}>
                    <button type="button" className="btn btn--ghost" onClick={onCancel} disabled={saving}>
                      Cancel
                    </button>
                    <button type="submit" className="btn btn--pill" disabled={saving}>
                      {saving ? 'Saving…' : 'Save changes'}
                    </button>
                  </div>
                </div>
              </form>
            )}
          </div>
        </div>
      </main>
    </div>
  )
}
