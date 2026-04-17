import client from './client'

export const notificationsApi = {
  list: (page = 0, size = 20) =>
    client.get('/notifications', { params: { page, size } }).then((r) => r.data),
  unreadCount: () =>
    client.get('/notifications/unread-count').then((r) => r.data.count),
  markRead: (id) => client.post(`/notifications/${id}/read`).then((r) => r.data),
  markAllRead: () => client.post('/notifications/read-all').then((r) => r.data),
  delete: (id) => client.delete(`/notifications/${id}`).then((r) => r.data),
}

export const NOTIFICATION_LABELS = {
  CLAIM_SUBMITTED: 'New claim',
  CLAIM_ACCEPTED: 'Claim accepted',
  CLAIM_REJECTED: 'Claim rejected',
  CLAIM_AUTO_REJECTED: 'Claim closed',
  DIRECT_RESPONSE: 'Possible match',
  REPORT_RETURNED: 'Handed over',
  REPORT_CANCELLED: 'Report cancelled',
  BARTER_OFFER_SUBMITTED: 'New offer',
  BARTER_OFFER_ACCEPTED: 'Offer accepted',
  BARTER_OFFER_REJECTED: 'Offer rejected',
  BARTER_OFFER_AUTO_REJECTED: 'Offer closed',
  BARTER_TRADE_COMPLETED: 'Trade completed',
  AUCTION_OUTBID: 'Outbid',
  AUCTION_NEW_BID: 'New bid',
  AUCTION_FORFEITED: 'Auction forfeited',
  AUCTION_WON: 'Auction won',
  AUCTION_ENDED_FINDER: 'Auction ended',
  AUCTION_NO_BIDS: 'No bids',
  AUCTION_PAID: 'Payment received',
  AUCTION_COMPLETED: 'Auction completed',
  ADMIN_ACCOUNT_BLOCKED: 'Account blocked',
  ADMIN_ACCOUNT_UNBLOCKED: 'Account restored',
  ADMIN_CONTENT_REMOVED: 'Content removed by admin',
}
