import { useEffect, useState } from 'react'
import { ACCEPTED_IMAGE_TYPES, MAX_PHOTOS, MAX_PHOTO_BYTES } from '../api/reports'

/** Client-side photo picker with previews. Caller receives the File[] via onChange. */
export default function PhotoPicker({ files, onChange, existingCount = 0 }) {
  const [previews, setPreviews] = useState([])
  const [error, setError] = useState(null)

  useEffect(() => {
    const urls = files.map((f) => URL.createObjectURL(f))
    setPreviews(urls)
    return () => urls.forEach((u) => URL.revokeObjectURL(u))
  }, [files])

  const remaining = MAX_PHOTOS - existingCount - files.length

  function onSelect(e) {
    setError(null)
    const picked = Array.from(e.target.files || [])
    const validated = []
    for (const f of picked) {
      if (!ACCEPTED_IMAGE_TYPES.includes(f.type)) {
        setError(`"${f.name}" isn't JPG/PNG/WEBP.`)
        continue
      }
      if (f.size > MAX_PHOTO_BYTES) {
        setError(`"${f.name}" is larger than 5 MB.`)
        continue
      }
      validated.push(f)
    }
    const next = [...files, ...validated].slice(0, MAX_PHOTOS - existingCount)
    onChange(next)
    e.target.value = '' // allow re-picking same file
  }

  function removeAt(i) {
    onChange(files.filter((_, idx) => idx !== i))
  }

  return (
    <div className="photo-picker">
      <div className="photo-picker__header">
        <span className="small muted">
          {MAX_PHOTOS - existingCount - files.length} slot{remaining === 1 ? '' : 's'} remaining · JPG / PNG / WEBP · 5 MB each
        </span>
      </div>

      {previews.length > 0 && (
        <ul className="photo-picker__grid">
          {previews.map((url, i) => (
            <li key={url} className="photo-thumb">
              <img src={url} alt="" />
              <button
                type="button"
                className="photo-thumb__remove"
                onClick={() => removeAt(i)}
                aria-label="Remove photo"
              >×</button>
            </li>
          ))}
        </ul>
      )}

      {remaining > 0 && (
        <label className="photo-picker__drop">
          <input
            type="file"
            accept={ACCEPTED_IMAGE_TYPES.join(',')}
            multiple
            onChange={onSelect}
            style={{ display: 'none' }}
          />
          <span>+ Add {previews.length === 0 ? 'photos' : 'more'}</span>
        </label>
      )}

      {error && <div className="alert" role="alert" style={{ marginTop: 12 }}>{error}</div>}
    </div>
  )
}
