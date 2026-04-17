import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import PhotoPicker from '../components/PhotoPicker'
import PhotoGallery from '../components/PhotoGallery'
import { reportsApi, ITEM_CATEGORIES, CONTACT_PREFERENCES, prettyEnum } from '../api/reports'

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
          verificationQuestions: d.verificationQuestions?.length ? d.verificationQuestions : [''],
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
    if (form.verificationQuestions.length <= 1) return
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
      navigate(`/reports/${id}`, { replace: true })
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
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>{form.title}</h1>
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
                <label htmlFor="itemDate">{isFound ? 'Date found' : 'Date lost'}</label>
                <input id="itemDate" type="date" className="input" required
                  max={new Date().toISOString().slice(0, 10)}
                  value={form.itemDate} onChange={(e) => set('itemDate', e.target.value)} />
              </div>

              <div className="field form-grid__full">
                <label htmlFor="location">Location</label>
                <input id="location" className="input" required maxLength={200}
                  value={form.location} onChange={(e) => set('location', e.target.value)} />
              </div>

              <div className="field form-grid__full">
                <label htmlFor="description">Description</label>
                <textarea id="description" className="input" required rows={4} maxLength={4000}
                  value={form.description} onChange={(e) => set('description', e.target.value)} />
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
                  <label htmlFor="contactPhone">Phone (11 digits)</label>
                  <input
                    id="contactPhone"
                    type="tel"
                    className="input"
                    required
                    inputMode="numeric"
                    pattern="\d{11}"
                    maxLength={11}
                    minLength={11}
                    title="Enter exactly 11 digits"
                    value={form.contactPhone}
                    onChange={(e) =>
                      set('contactPhone', e.target.value.replace(/\D/g, '').slice(0, 11))
                    }
                    placeholder="03001234567"
                  />
                  {form.contactPhone.length > 0 && form.contactPhone.length < 11 && (
                    <span className="small muted">
                      {11 - form.contactPhone.length} more digit{11 - form.contactPhone.length === 1 ? '' : 's'} needed
                    </span>
                  )}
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
                  <p className="small muted" style={{ marginBottom: 10 }}>
                    You can't delete the last photo on a found report — add another first.
                  </p>
                )}
                <PhotoPicker files={newPhotos} onChange={setNewPhotos} existingCount={existingPhotos.length} />
              </div>

              {isFound && (
                <div className="form-grid__full">
                  <span className="eyebrow">Verification questions (private · 1 to 3 required)</span>
                  <div className="stack-sm" style={{ marginTop: 12 }}>
                    {form.verificationQuestions.map((q, i) => (
                      <div key={i} className="vq-row">
                        <input className="input" maxLength={500}
                          value={q} onChange={(e) => setVQ(i, e.target.value)} />
                        {form.verificationQuestions.length > 1 && (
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
