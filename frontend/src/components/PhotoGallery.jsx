import { useState } from 'react'

export default function PhotoGallery({ urls = [], onDelete }) {
  const [active, setActive] = useState(0)
  if (urls.length === 0) return null
  const current = urls[Math.min(active, urls.length - 1)]

  return (
    <div className="gallery">
      <div className="gallery__main">
        <img src={current} alt="" />
      </div>

      {urls.length > 1 && (
        <ul className="gallery__thumbs">
          {urls.map((u, i) => (
            <li key={u}>
              <button
                type="button"
                className={`gallery__thumb ${i === active ? 'gallery__thumb--active' : ''}`}
                onClick={() => setActive(i)}
                aria-label={`Photo ${i + 1}`}
              >
                <img src={u} alt="" />
              </button>
            </li>
          ))}
        </ul>
      )}

      {onDelete && (
        <div className="cluster" style={{ marginTop: 12 }}>
          <button
            type="button"
            className="btn btn--ghost btn--sm"
            onClick={() => onDelete(filenameOf(current))}
          >
            Delete this photo
          </button>
        </div>
      )}
    </div>
  )
}

function filenameOf(url) {
  return url.substring(url.lastIndexOf('/') + 1)
}
