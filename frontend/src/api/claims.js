import client from './client'

export const claimsApi = {
  questions: (reportId) => client.get(`/reports/${reportId}/claim-form`).then((r) => r.data),
  submit: (reportId, answers) =>
    client.post(`/reports/${reportId}/claims`, { answers }).then((r) => r.data),
  incoming: () => client.get('/claims/incoming').then((r) => r.data),
  outgoing: () => client.get('/claims/outgoing').then((r) => r.data),
  get: (id) => client.get(`/claims/${id}`).then((r) => r.data),
  accept: (id) => client.post(`/claims/${id}/accept`).then((r) => r.data),
  reject: (id, reason) => client.post(`/claims/${id}/reject`, { reason }).then((r) => r.data),
  withdraw: (id) => client.post(`/claims/${id}/withdraw`).then((r) => r.data),
  markNotReceived: (id) => client.post(`/claims/${id}/not-received`).then((r) => r.data),
}

export const REJECT_REASONS = [
  'ANSWERS_INCORRECT',
  'NOT_THE_OWNER',
  'INSUFFICIENT_DETAIL',
  'ALREADY_RETURNED',
  'OTHER',
]
