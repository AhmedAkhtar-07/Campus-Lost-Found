import client from './client'

export const auctionsApi = {
  start: (reportId, body) =>
    client.post(`/reports/${reportId}/start-auction`, body).then((r) => r.data),
  browse: (params) => client.get('/auctions', { params }).then((r) => r.data),
  mine: () => client.get('/auctions/me').then((r) => r.data),
  get: (id) => client.get(`/auctions/${id}`).then((r) => r.data),
  bid: (id, amount) => client.post(`/auctions/${id}/bids`, { amount }).then((r) => r.data),
  createPaymentIntent: (id) =>
    client.post(`/auctions/${id}/payment-intent`).then((r) => r.data),
  confirmPayment: (id) =>
    client.post(`/auctions/${id}/payment/confirm`).then((r) => r.data),
  confirmCompletion: (id) =>
    client.post(`/auctions/${id}/confirm`).then((r) => r.data),
  cancel: (id) => client.post(`/auctions/${id}/cancel`).then((r) => r.data),
}

export const stripeConfigApi = {
  get: () => client.get('/payments/config').then((r) => r.data),
}
