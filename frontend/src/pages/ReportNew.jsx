import { useState, useEffect } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import TopNav from '../components/TopNav'
import PhotoPicker from '../components/PhotoPicker'
import { reportsApi, ITEM_CATEGORIES, CONTACT_PREFERENCES, prettyEnum } from '../api/reports'

const today = () => new Date().toISOString().slice(0, 10)

export default function ReportNew() {
  const navigate = useNavigate()
  const [search] = useSearchParams()

  const [form, setForm] = useState({
    type: search.get('type') === 'FOUND' ? 'FOUND' : 'LOST',
    title: '',
    category: 'OTHER',
    description: '',
    location: '',
    itemDate: today(),
    contactPreference: 'EMAIL',
    contactPhone: '',
    verificationQuestions: [''],
  })
  const [photos, setPhotos] = useState([])
  const [error, setError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [respondingTo, setRespondingTo] = useState(null)

  useEffect(() => {
    const t = search.get('type')
    if (t === 'LOST' || t === 'FOUND') setForm((f) => ({ ...f, type: t }))

    const prefillId = search.get('prefillFrom')
    if (prefillId) {
      reportsApi.get(prefillId).then((d) => {
        const src = d.report
        setRespondingTo({ id: src.id, title: src.title, description: src.description })
        setForm((f) => ({
          ...f,
          type: 'FOUND',
          title: src.title,              // suggest the same title; user can edit
          category: src.category,        // very likely the same category
          description: src.description,  // inherited (hidden in UI on this flow)
          // location/date intentionally NOT copied — those describe where/when *they* found it
        }))
      }).catch(() => {/* silently ignore */})
    }
  }, [search])

  function set(key, value) { setForm((f) => ({ ...f, [key]: value })) }

  function setVQ(i, v) {
    const next = [...form.verificationQuestions]
    next[i] = v
    set('verificationQuestions', next)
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
      const prefillId = search.get('prefillFrom')
      const body = {
        ...form,
        contactPhone: needsPhone(form.contactPreference) ? form.contactPhone.trim() : null,
        verificationQuestions:
          form.type === 'FOUND'
            ? form.verificationQuestions.map((q) => q.trim()).filter(Boolean)
            : null,
        respondsToReportId:
          form.type === 'FOUND' && prefillId ? Number(prefillId) : null,
      }
      const created = await reportsApi.create(body)
      if (photos.length > 0) {
        try {
          await reportsApi.uploadPhotos(created.id, photos)
        } catch (uploadErr) {
          // Report was saved but photo upload failed — surface a soft warning
          setError(
            'Report created, but photos failed to upload: ' +
            (uploadErr.response?.data?.message || 'unknown error') +
            '. You can add them from the edit screen.'
          )
        }
      }
      navigate(`/reports/${created.id}`, { replace: true })
    } catch (err) {
      const fields = err.response?.data?.fields
      const msg = err.response?.data?.message || 'Could not save the report.'
      setError(fields ? `${msg} (${Object.values(fields).join(', ')})` : msg)
    } finally {
      setSubmitting(false)
    }
  }

  const isFound = form.type === 'FOUND'
  const phoneNeeded = needsPhone(form.contactPreference)
  const photoMissing = isFound && photos.length === 0

  return (
    <div className="page">
      <TopNav />
      <main className="container">
        <div className="stack-lg">
          <div className="stack-sm">
            <span className="eyebrow">New report</span>
            <h1 className="display">
              Report <span className="italic-fancy">{isFound ? 'something found' : 'something lost'}</span>
            </h1>
            <p className="muted">Fill in the details so others can identify the item.</p>
          </div>

          {respondingTo && (
            <div className="alert alert--outline" role="status">
              You're responding to a lost report:&nbsp;
              <Link to={`/reports/${respondingTo.id}`} className="italic-fancy">
                "{respondingTo.title}"
              </Link>
              . Submit a found report below — the owner will see it in their matches.
            </div>
          )}

          <div className="type-toggle">
            <button
              type="button"
              className={`type-toggle__btn ${form.type === 'LOST' ? 'type-toggle__btn--active' : ''}`}
              onClick={() => set('type', 'LOST')}
            >
              I lost something
            </button>
            <button
              type="button"
              className={`type-toggle__btn ${form.type === 'FOUND' ? 'type-toggle__btn--active' : ''}`}
              onClick={() => set('type', 'FOUND')}
            >
              I found something
            </button>
          </div>

          <form onSubmit={onSubmit} className="form-card">
            <div className="form-grid">
              <div className="field form-grid__full">
                <label htmlFor="title">Title</label>
                <input
                  id="title" className="input" required maxLength={200}
                  value={form.title}
                  onChange={(e) => set('title', e.target.value)}
                  placeholder="e.g. Black Jansport backpack"
                />
              </div>

              <div className="field">
                <label htmlFor="category">Category</label>
                <select id="category" className="input" required
                  value={form.category} onChange={(e) => set('category', e.target.value)}>
                  {ITEM_CATEGORIES.map((c) => (
                    <option key={c} value={c}>{prettyEnum(c)}</option>
                  ))}
                </select>
              </div>

              <div className="field">
                <label htmlFor="itemDate">{isFound ? 'Date found' : 'Date lost'}</label>
                <input id="itemDate" type="date" className="input" required
                  max={today()} value={form.itemDate}
                  onChange={(e) => set('itemDate', e.target.value)} />
              </div>

              <div className="field form-grid__full">
                <label htmlFor="location">{isFound ? 'Where you found it' : 'Last seen at'}</label>
                <input id="location" className="input" required maxLength={200}
                  value={form.location} onChange={(e) => set('location', e.target.value)}
                  placeholder="e.g. Library, 2nd floor study area" />
              </div>

              {!respondingTo && (
                <div className="field form-grid__full">
                  <label htmlFor="description">Description</label>
                  <textarea id="description" className="input" required rows={4} maxLength={4000}
                    value={form.description} onChange={(e) => set('description', e.target.value)}
                    placeholder="Distinctive features, colour, brand, contents…" />
                </div>
              )}
              {respondingTo && (
                <div className="form-grid__full">
                  <span className="eyebrow" style={{ display: 'block', marginBottom: 8 }}>
                    Description (from the lost report)
                  </span>
                  <p className="small muted" style={{ marginBottom: 8 }}>
                    Using the lost report's description — the verification questions below are what confirm you have this item.
                  </p>
                  <p style={{
                    padding: 'var(--s-3)',
                    border: '1px solid var(--color-line-faint)',
                    background: '#fafafa',
                    fontSize: 'var(--fs-sm)',
                    whiteSpace: 'pre-wrap',
                    margin: 0,
                  }}>
                    {respondingTo.description}
                  </p>
                </div>
              )}

              <div className="field">
                <label htmlFor="contactPreference">Contact preference</label>
                <select id="contactPreference" className="input" required
                  value={form.contactPreference}
                  onChange={(e) => set('contactPreference', e.target.value)}>
                  {CONTACT_PREFERENCES.map((c) => (
                    <option key={c} value={c}>{prettyEnum(c)}</option>
                  ))}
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
                  {isFound ? (
                    <>
                      Photos <span className="req">* required · at least 1</span>
                    </>
                  ) : (
                    <>Photos (optional · up to 5)</>
                  )}
                </span>
                {isFound && (
                  <p className="small muted" style={{ marginBottom: 10 }}>
                    A clear photo helps the rightful owner verify this is their item.
                  </p>
                )}
                <div className={isFound && photoMissing ? 'photo-picker--required' : ''}>
                  <PhotoPicker files={photos} onChange={setPhotos} />
                </div>
              </div>

              {isFound && (
                <div className="form-grid__full">
                  <div className="stack-sm" style={{ marginBottom: 'var(--s-3)' }}>
                    <span className="eyebrow">Verification questions (private · 1 to 3 required)</span>
                    <p className="small muted">
                      Asked of anyone claiming this item. Use details only the real owner would know.
                    </p>
                  </div>
                  <div className="stack-sm">
                    {form.verificationQuestions.map((q, i) => (
                      <div key={i} className="vq-row">
                        <input className="input" maxLength={500} value={q}
                          onChange={(e) => setVQ(i, e.target.value)}
                          placeholder={`Question ${i + 1}`} />
                        {form.verificationQuestions.length > 1 && (
                          <button type="button" className="btn btn--ghost btn--sm" onClick={() => removeVQ(i)}>
                            Remove
                          </button>
                        )}
                      </div>
                    ))}
                    {form.verificationQuestions.length < 3 && (
                      <button type="button" className="btn btn--ghost btn--sm" onClick={addVQ}>
                        + Add question
                      </button>
                    )}
                  </div>
                </div>
              )}

              {error && <div className="alert form-grid__full" role="alert">{error}</div>}

              <div className="form-grid__full" style={{ display: 'flex', justifyContent: 'flex-end', gap: 'var(--s-3)', alignItems: 'center' }}>
                {photoMissing && (
                  <span className="small muted" style={{ marginRight: 'auto' }}>
                    Add at least one photo to submit a found report.
                  </span>
                )}
                <button type="button" className="btn btn--ghost" onClick={() => navigate(-1)}>
                  Cancel
                </button>
                <button type="submit" className="btn btn--pill" disabled={submitting || photoMissing}>
                  {submitting ? 'Submitting…' : 'Submit report'}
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
