import client from './client'

function clean(params) {
  const out = {}
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== '' && v !== null && v !== undefined) out[k] = v
  })
  return out
}

export const reportsApi = {
  list: (params) => client.get('/reports', { params: clean(params) }).then((r) => r.data),
  mine: (params) => client.get('/reports/me', { params: clean(params) }).then((r) => r.data),
  get: (id) => client.get(`/reports/${id}`).then((r) => r.data),
  create: (body, files = []) => {
    const fd = new FormData()
    fd.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    for (const f of files) fd.append('files', f)
    return client.post('/reports', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data)
  },
  update: (id, body) => client.put(`/reports/${id}`, body).then((r) => r.data),
  setStatus: (id, status) =>
    client.patch(`/reports/${id}/status`, { status }).then((r) => r.data),
  confirmReceipt: (id) =>
    client.post(`/reports/${id}/confirm-receipt`).then((r) => r.data),
  confirmHandover: (id) =>
    client.post(`/reports/${id}/confirm-handover`).then((r) => r.data),
  expire: (id) =>
    client.post(`/reports/${id}/expire`).then((r) => r.data),
  uploadPhotos: (id, files) => {
    const fd = new FormData()
    for (const f of files) fd.append('files', f)
    return client.post(`/reports/${id}/photos`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data)
  },
  deletePhoto: (id, filename) =>
    client.delete(`/reports/${id}/photos/${encodeURIComponent(filename)}`).then((r) => r.data),
}

export const MAX_PHOTOS = 5
export const MAX_PHOTO_BYTES = 5 * 1024 * 1024
export const ACCEPTED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']

export const ITEM_CATEGORIES = [
  'BOOKS',
  'ELECTRONICS',
  'CLOTHING',
  'ACCESSORIES',
  'DOCUMENTS',
  'KEYS',
  'BAGS',
  'WATER_BOTTLE',
  'STATIONERY',
  'WALLET',
  'JEWELRY',
  'EYEWEAR',
  'OTHER',
]

export const CONTACT_PREFERENCES = ['EMAIL', 'PHONE', 'BOTH']

export function prettyEnum(s) {
  if (!s) return ''
  return s.toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase())
}
