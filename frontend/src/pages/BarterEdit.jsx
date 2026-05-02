import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import PhotoPicker from '../components/PhotoPicker'
import PhotoGallery from '../components/PhotoGallery'
import PhoneInput from '../components/PhoneInput'
import { barterApi } from '../api/barter'
import { ITEM_CATEGORIES, CONTACT_PREFERENCES, prettyEnum } from '../api/reports'

export default function BarterEdit() {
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
    barterApi.get(id)
      .then((d) => {
        if (!d.listing.isOwner) { navigate(`/barter/${id}`, { replace: true }); return }
        if (d.listing.status !== 'ACTIVE') {
          setError(`Listings can only be edited while ACTIVE (current: ${d.listing.status}).`)
          return
        }
        const l = d.listing
        setForm({
          title: l.title,
          category: l.category,
          description: l.description,
          location: l.location || '',
          itemCondition: l.itemCondition || '',
          wantsCategory: l.wantsCategory,
          wantsDescription: l.wantsDescription,
          contactPreference: l.contactPreference,
          contactPhone: l.contactPhone || '',
        })
        setExistingPhotos(l.photoUrls || [])
      })
      .catch((e) => setError(e.response?.data?.message || 'Failed to load.'))
      .finally(() => setLoading(false))
  }, [id, navigate])

  function set(key, value) { setForm((f) => ({ ...f, [key]: value })) }

  async function onSubmit(e) {
    e.preventDefault()
    setError(null)
    setSubmitting(true)
    try {
      const body = {
        ...form,
        contactPhone: needsPhone(form.contactPreference) ? form.contactPhone.trim() : null,
        location: form.location.trim() || null,
        itemCondition: form.itemCondition || null,
      }
      await barterApi.update(id, body)
      if (newPhotos.length > 0) {
        await barterApi.uploadListingPhotos(id, newPhotos)
      }
      navigate(`/barter/${id}`, { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Update failed.')
    } finally { setSubmitting(false) }
  }

  async function onDeletePhoto(filename) {
    if (existingPhotos.length === 1) {
      setError('Listings must keep at least one photo. Add another before removing this one.')
      return
    }
    if (!window.confirm('Remove this photo?')) return
    setPhotoBusy(true)
    try {
      const updated = await barterApi.deleteListingPhoto(id, filename)
      setExistingPhotos(updated.photoUrls || [])
    } catch (err) {
      setError(err.response?.data?.message || 'Could not delete photo.')
    } finally { setPhotoBusy(false) }
  }

  if (loading) return <div className="page"><TopNav /><main className="container"><p className="italic-fancy muted">Loading…</p></main></div>
  if (!form) return <div className="page"><TopNav /><main className="container"><div className="alert">{error}</div></main></div>

  const phoneNeeded = needsPhone(form.contactPreference)

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">Edit listing</span>
            <h1 className="display" style={{ fontSize: 'var(--fs-xl)' }}>{form.title}</h1>
          </div>

          <form onSubmit={onSubmit} className="form-card">
            <div className="form-grid">
              <div className="field form-grid__full">
                <label htmlFor="title">Item you have</label>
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
                <label htmlFor="location">Preferred meeting spot (optional)</label>
                <input id="location" className="input" maxLength={200}
                  value={form.location} onChange={(e) => set('location', e.target.value)} />
              </div>

              <div className="field">
                <label htmlFor="itemCondition">Condition</label>
                <select id="itemCondition" className="input"
                  value={form.itemCondition} onChange={(e) => set('itemCondition', e.target.value)}>
                  <option value="">— Select —</option>
                  <option value="Like new">Like new</option>
                  <option value="Good">Good</option>
                  <option value="Fair">Fair</option>
                  <option value="Used">Used</option>
                </select>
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
                <label htmlFor="wantsCategory">Category you want</label>
                <select id="wantsCategory" className="input" required
                  value={form.wantsCategory} onChange={(e) => set('wantsCategory', e.target.value)}>
                  {ITEM_CATEGORIES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
                </select>
              </div>

              <div className="field">
                <label htmlFor="contactPreference">Contact preference</label>
                <select id="contactPreference" className="input" required
                  value={form.contactPreference}
                  onChange={(e) => set('contactPreference', e.target.value)}>
                  {CONTACT_PREFERENCES.map((c) => <option key={c} value={c}>{prettyEnum(c)}</option>)}
                </select>
              </div>

              <div className="field form-grid__full">
                <label htmlFor="wantsDesc">What you want in exchange</label>
                <textarea id="wantsDesc" className="input" required rows={3} maxLength={1000}
                  value={form.wantsDescription} onChange={(e) => set('wantsDescription', e.target.value)} />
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
                  Photos (required · at least 1) · {existingPhotos.length + newPhotos.length}/5
                </span>
                {existingPhotos.length > 0 && (
                  <div style={{ marginBottom: 16 }}>
                    <PhotoGallery urls={existingPhotos} onDelete={photoBusy ? null : onDeletePhoto} />
                  </div>
                )}
                {existingPhotos.length === 1 && (
                  <p className="field-error" style={{ marginBottom: 10 }}>
                    You can't delete the last photo — add another first.
                  </p>
                )}
                <PhotoPicker files={newPhotos} onChange={setNewPhotos} existingCount={existingPhotos.length} />
              </div>

              {error && <div className="alert form-grid__full">{error}</div>}

              <div className="form-grid__full" style={{ display: 'flex', justifyContent: 'flex-end', gap: 'var(--s-3)' }}>
                <button type="button" className="btn btn--ghost" onClick={() => navigate(`/barter/${id}`)}>Cancel</button>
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

function needsPhone(pref) { return pref === 'PHONE' || pref === 'BOTH' }
