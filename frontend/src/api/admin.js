import client from './client'

export const adminApi = {
  // Users
  listUsers: (params = {}) =>
    client.get('/admin/users', { params }).then((r) => r.data),
  block: (id, reason) =>
    client.post(`/admin/users/${id}/block`, { reason }).then((r) => r.data),
  unblock: (id) =>
    client.post(`/admin/users/${id}/unblock`).then((r) => r.data),

  // Analytics
  analytics: (params = {}) =>
    client.get('/admin/analytics', { params }).then((r) => r.data),

  // Moderation — reports / barters / auctions
  listReports: (params = {}) =>
    client.get('/admin/reports', { params }).then((r) => r.data),
  deleteReport: (id, reason) =>
    client.delete(`/admin/reports/${id}`, { data: { reason } }).then((r) => r.data),
  listBarters: (params = {}) =>
    client.get('/admin/barters', { params }).then((r) => r.data),
  deleteBarter: (id, reason) =>
    client.delete(`/admin/barters/${id}`, { data: { reason } }).then((r) => r.data),
  listAuctions: (params = {}) =>
    client.get('/admin/auctions', { params }).then((r) => r.data),
  deleteAuction: (id, reason) =>
    client.delete(`/admin/auctions/${id}`, { data: { reason } }).then((r) => r.data),
}
