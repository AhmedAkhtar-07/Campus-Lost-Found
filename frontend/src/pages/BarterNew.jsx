import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import TopNav from '../components/TopNav'
import PhotoPicker from '../components/PhotoPicker'
import PhoneInput from '../components/PhoneInput'
import { barterApi } from '../api/barter'
import { ITEM_CATEGORIES, CONTACT_PREFERENCES, prettyEnum } from '../api/reports'

export default function BarterNew() {
  const navigate = useNavigate()
  const [form, setForm] = useState({
    title: '',
    category: 'OTHER',
    description: '',
    location: '',
    itemCondition: '',
    wantsCategory: 'OTHER',
    wantsDescription: '',
    contactPreference: 'EMAIL',
    contactPhone: '',
  })
  const [photos, setPhotos] = useState([])
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)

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
      const created = await barterApi.create(body)
      if (photos.length > 0) {
        try { await barterApi.uploadListingPhotos(created.id, photos) }
        catch (uploadErr) {
          setError('Listing created, but photos failed: ' +
            (uploadErr.response?.data?.message || 'unknown') +
            '. Add them later.')
        }
      }
      navigate(`/barter/${created.id}`, { replace: true })
    } catch (err) {
      setError(err.response?.data?.message || 'Could not create listing.')
    } finally { setSubmitting(false) }
  }

  const phoneNeeded = needsPhone(form.contactPreference)
  const photoMissing = photos.length === 0

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">New barter listing</span>
            <h1 className="display">List something to <span className="italic-fancy">trade</span></h1>
            <p className="muted">Tell others what you have and what you'd like in exchange.</p>
          </div>

          <form onSubmit={onSubmit} className="form-card">
            <div className="form-grid">
              <div className="field form-grid__full">
                <label htmlFor="title">Item you have</label>
                <input id="title" className="input" required maxLength={200}
                  value={form.title} onChange={(e) => set('title', e.target.value)}
                  placeholder="e.g. Casio fx-991ES calculator" />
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
                  value={form.location} onChange={(e) => set('location', e.target.value)}
                  placeholder="e.g. Library lobby" />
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
                  value={form.description} onChange={(e) => set('description', e.target.value)}
                  placeholder="Condition, brand, what makes it worth trading…" />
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
                  value={form.wantsDescription} onChange={(e) => set('wantsDescription', e.target.value)}
                  placeholder="e.g. A graphing calculator in working condition, or a discrete maths textbook." />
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
                  Photos <span className="req">* required · at least 1</span>
                </span>
                <p className="small muted" style={{ marginBottom: 10 }}>
                  Show what you're offering — the other side needs to see the item.
                </p>
                <div className={photoMissing ? 'photo-picker--required' : ''}>
                  <PhotoPicker files={photos} onChange={setPhotos} />
                </div>
              </div>

              {error && <div className="alert form-grid__full">{error}</div>}

              <div className="form-grid__full" style={{ display: 'flex', justifyContent: 'flex-end', gap: 'var(--s-3)', alignItems: 'center' }}>
                {photoMissing && (
                  <span className="small muted" style={{ marginRight: 'auto' }}>
                    Add at least one photo to list this item.
                  </span>
                )}
                <button type="button" className="btn btn--ghost" onClick={() => navigate(-1)}>Cancel</button>
                <button type="submit" className="btn btn--pill" disabled={submitting || photoMissing}>
                  {submitting ? 'Listing…' : 'List for trade'}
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
