import client from './client'

function clean(params) {
  const out = {}
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== '' && v !== null && v !== undefined) out[k] = v
  })
  return out
}

export const barterApi = {
  // Listings
  browse: (params) => client.get('/barter', { params: clean(params) }).then((r) => r.data),
  mine: () => client.get('/barter/me').then((r) => r.data),
  get: (id) => client.get(`/barter/${id}`).then((r) => r.data),
  create: (body) => client.post('/barter', body).then((r) => r.data),
  update: (id, body) => client.put(`/barter/${id}`, body).then((r) => r.data),
  cancel: (id) => client.post(`/barter/${id}/cancel`).then((r) => r.data),
  uploadListingPhotos: (id, files) => {
    const fd = new FormData()
    files.forEach((f) => fd.append('files', f))
    return client.post(`/barter/${id}/photos`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data)
  },
  deleteListingPhoto: (id, filename) =>
    client.delete(`/barter/${id}/photos/${encodeURIComponent(filename)}`).then((r) => r.data),

  // Offers
  submitOffer: (listingId, body) =>
    client.post(`/barter/${listingId}/offers`, body).then((r) => r.data),
  uploadOfferPhotos: (offerId, files) => {
    const fd = new FormData()
    files.forEach((f) => fd.append('files', f))
    return client.post(`/barter-offers/${offerId}/photos`, fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
    }).then((r) => r.data)
  },
  incomingOffers: () => client.get('/barter-offers/incoming').then((r) => r.data),
  outgoingOffers: () => client.get('/barter-offers/outgoing').then((r) => r.data),
  getOffer: (id) => client.get(`/barter-offers/${id}`).then((r) => r.data),
  acceptOffer: (id) => client.post(`/barter-offers/${id}/accept`).then((r) => r.data),
  rejectOffer: (id, reason) =>
    client.post(`/barter-offers/${id}/reject`, { reason }).then((r) => r.data),
  withdrawOffer: (id) => client.delete(`/barter-offers/${id}`).then((r) => r.data),
  confirmTrade: (id) => client.post(`/barter-offers/${id}/confirm`).then((r) => r.data),
}

export const BARTER_REJECT_REASONS = [
  'NOT_INTERESTED',
  'ITEM_MISMATCH',
  'CONDITION_UNSATISFACTORY',
  'ANOTHER_OFFER_ACCEPTED',
  'OTHER',
]
