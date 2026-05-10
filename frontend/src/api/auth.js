import client from './client'

export const authApi = {
  register: (data) => client.post('/auth/register', data).then((r) => r.data),
  login: (data) => client.post('/auth/login', data).then((r) => r.data),
  logout: () => client.post('/auth/logout').then((r) => r.data),
  me: () => client.get('/auth/me').then((r) => r.data),
  updateMe: (data) => client.patch('/auth/me', data).then((r) => r.data),
  forgotPassword: (email) =>
    client.post('/auth/forgot-password', { email }).then((r) => r.data),
  verifyResetCode: (email, code) =>
    client.post('/auth/verify-reset-code', { email, code }).then((r) => r.data),
  resetPassword: (email, code, newPassword) =>
    client.post('/auth/reset-password', { email, code, newPassword }).then((r) => r.data),
  google: (idToken) =>
    client.post('/auth/google', { idToken }).then((r) => r.data),
}
