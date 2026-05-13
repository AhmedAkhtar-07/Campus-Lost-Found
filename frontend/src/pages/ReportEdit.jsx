import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import PhotoPicker from '../components/PhotoPicker'
import PhotoGallery from '../components/PhotoGallery'
import PhoneInput from '../components/PhoneInput'
import { reportsApi, ITEM_CATEGORIES, CONTACT_PREFERENCES, prettyEnum } from '../api/reports'

// datetime-local needs `YYYY-MM-DDTHH:mm`
function nowLocal() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}
function toDtLocal(value) {
  if (!value) return ''
  // API value can be `YYYY-MM-DDTHH:mm:ss` or with offset; trim seconds for the input.
  const s = String(value)
  const m = s.match(/^(\d{4}-\d{2}-\d{2})T(\d{2}:\d{2})/)
  return m ? `${m[1]}T${m[2]}` : ''
}

export default function ReportEdit() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [form, setForm] = useState(null)
  const [existingPhotos, setExistingPhotos] = useState([])
  const [newPhotos, setNewPhotos] = useState([])
  const [photoBusy, setPhotoBusy] = useState(false)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    reportsApi.get(id)
      .then((d) => {
        if (!d.isOwner) { navigate(`/reports/${id}`, { replace: true }); return }
        const r = d.report
        setForm({
          type: r.type,
          title: r.title,
          category: r.category,
          description: r.description,
          location: r.location,
          itemDate: r.itemDate,
          contactPreference: r.contactPreference,
          contactPhone: d.contactPhone || '',
          verificationQuestions: d.verificationQuestions?.length >= 2
            ? d.verificationQuestions
            : [...(d.verificationQuestions || []), '', ''].slice(0, 2),
        })
        setExistingPhotos(r.photoUrls || [])
      })
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [id, navigate])

  function set(key, value) { setForm((f) => ({ ...f, [key]: value })) }
  function setVQ(i, v) {
    const next = [...form.verificationQuestions]; next[i] = v; set('verificationQuestions', next)
  }
  function addVQ() {
    if (form.verificationQuestions.length >= 3) return
    set('verificationQuestions', [...form.verificationQuestions, ''])
  }
  function removeVQ(i) {
    if (form.verificationQuestions.length <= 2) return
    set('verificationQuestions', form.verificationQuestions.filter((_, idx) => idx !== i))
  }

  async function onSubmit(e) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const body = {
        ...form,
        contactPhone: needsPhone(form.contactPreference) ? form.contactPhone.trim() : null,
        verificationQuestions:
          form.type === 'FOUND'
            ? form.verificationQuestions.map((q) => q.trim()).filter(Boolean)
            : null,
      }
      await reportsApi.update(id, body)
      if (newPhotos.length > 0) {
        await reportsApi.uploadPhotos(id, newPhotos)
      }
      navigate(`/reports/${id}`, {
        replace: true,
        state: { flash: 'Changes saved.' },
      })
    } catch (err) {
      setError(err.response?.data?.message || 'Update failed.')
    } finally {
      setSubmitting(false)
    }
  }

  async function onDeletePhoto(filename) {
    // Enforce: FOUND reports must retain at least one photo
    if (form?.type === 'FOUND' && existingPhotos.length === 1) {
      setError("Found reports must keep at least one photo. Add another before removing this one.")
      return
    }
    if (!window.confirm('Remove this photo?')) return
    setPhotoBusy(true)
    try {
      const updated = await reportsApi.deletePhoto(id, filename)
      setExistingPhotos(updated.photoUrls || [])
    } catch (err) {
      setError(err.response?.data?.message || 'Could not delete photo.')
    } finally {
      setPhotoBusy(false)
    }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  if (!form) return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>

  const isFound = form.type === 'FOUND'
  const phoneNeeded = needsPhone(form.contactPreference)

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Edit report</span>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>
              {form.title}
              <span style={{
                marginLeft: 12,
                fontSize: 12,
                fontWeight: 600,
                letterSpacing: '0.04em',
                padding: '4px 10px',
                borderRadius: 999,
                background: isFound ? '#e8f5e9' : '#fff3e0',
                color: isFound ? '#1b5e20' : '#b35900',
                verticalAlign: 'middle',
              }}>{form.type}</span>
            </h1>
            <p className="muted small" style={{ marginTop: 4 }}>Type is fixed once a report is created.</p>
          </div>

          <form onSubmit={onSubmit} className="form-card">
            <div className="form-grid">
              <div className="field form-grid__full">
                <label htmlFor="title">Title</label>
                <input id="title" className="input" required maxLength={200}
                  value={form.title} onChange={(e) => set('title', e.target.value)} />
              </div>

              <div className="field">
                <label htmlFor="category">Category</label>
                <select id="category" className="input" required
                  value={form.category} onChange={(e) => set('category', e.target.value)}>
                  {ITEM_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
                </select>
              </div>

              <div className="field">
                <label htmlFor="itemDate">{isFound ? 'Date & time found' : 'Date & time lost'}</label>
                <input id="itemDate" type="datetime-local" className="input" required
                  min="1992-01-01T00:00" max={nowLocal()}
                  value={toDtLocal(form.itemDate)} onChange={(e) => set('itemDate', e.target.value)} />
              </div>

              <div className="field form-grid__full">
                <label htmlFor="location">Location</label>
                <input id="location" className="input" required maxLength={200}
                  value={form.location} onChange={(e) => set('location', e.target.value)} />
              </div>

              <div className="field form-grid__full">
                <label htmlFor="description">Description</label>
                <textarea id="description" className="input" required rows={4} maxLength={1000}
                  value={form.description} onChange={(e) => set('description', e.target.value)} />
                <span className="small muted" style={{ alignSelf: 'flex-end' }}>
                  {form.description.length} / 1000
                </span>
              </div>

              <div className="field">
                <label htmlFor="contactPreference">Contact preference</label>
                <select id="contactPreference" className="input" required
                  value={form.contactPreference}
                  onChange={(e) => set('contactPreference', e.target.value)}>
                  {CONTACT_PREFERENCES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
                </select>
              </div>

              {phoneNeeded && (
                <div className="field">
                  <label htmlFor="contactPhone">Phone</label>
                  <PhoneInput
                    id="contactPhone"
                    value={form.contactPhone}
                    onChange={(v) => set('contactPhone', v)}
                  />
                </div>
              )}

              <div className="form-grid__full">
                <span className="eyebrow" style={{ display: 'block', marginBottom: 8 }}>
                  Photos {isFound ? '(required · at least 1)' : '(optional)'} · {existingPhotos.length + newPhotos.length}/5
                </span>
                {existingPhotos.length > 0 && (
                  <div style={{ marginBottom: 16 }}>
                    <PhotoGallery urls={existingPhotos} onDelete={photoBusy ? null : onDeletePhoto} />
                  </div>
                )}
                {isFound && existingPhotos.length === 1 && (
                  <p className="field-error" style={{ marginBottom: 10 }}>
                    You can't delete the last photo on a found report — add another first.
                  </p>
                )}
                <PhotoPicker files={newPhotos} onChange={setNewPhotos} existingCount={existingPhotos.length} />
              </div>

              {isFound && (
                <div className="form-grid__full">
                  <span className="eyebrow">Verification questions (private · 2 to 3 required)</span>
                  <div className="stack-sm" style={{ marginTop: 12 }}>
                    {form.verificationQuestions.map((q, i) => (
                      <div key={i} className="vq-row">
                        <input className="input" maxLength={500}
                          value={q} onChange={(e) => setVQ(i, e.target.value)} />
                        {form.verificationQuestions.length > 2 && (
                          <button type="button" className="btn btn--ghost btn--sm" onClick={() => removeVQ(i)}>Remove</button>
                        )}
                      </div>
                    ))}
                    {form.verificationQuestions.length < 3 && (
                      <button type="button" className="btn btn--ghost btn--sm" onClick={addVQ}>+ Add question</button>
                    )}
                  </div>
                </div>
              )}

              {error && <div className="alert form-grid__full">{error}</div>}

              <div className="form-grid__full" style={{ display: 'flex', justifyContent: 'flex-end', gap: 'var(--s-3)' }}>
                <button type="button" className="btn btn--ghost" onClick={() => navigate(`/reports/${id}`)}>Cancel</button>
                <button type="submit" className="btn btn--pill" disabled={submitting}>
                  {submitting ? 'Saving…' : 'Save changes'}
                </button>
              </div>
            </div>
          </form>
        </div>
      </main>
    </div>
  )
}

function needsPhone(pref) {
  return pref === 'PHONE' || pref === 'BOTH'
}
