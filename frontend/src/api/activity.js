import client from './client'

export const activityApi = {
  feed: () => client.get('/me/activity').then((r) => r.data),
}

export const ACTIVITY_LABELS = {
  REPORT_POSTED: 'Report posted',
  REPORT_RESOLVED: 'Report resolved',
  CLAIM_SUBMITTED: 'Claim submitted',
  CLAIM_ANSWERED: 'Claim answered',
  CLAIM_RECEIVED: 'Claim received',
  CLAIM_RESPONDED: 'Claim responded',
  OFFER_SUBMITTED: 'Offer submitted',
  OFFER_ANSWERED: 'Offer answered',
  OFFER_RECEIVED: 'Offer received',
  OFFER_RESPONDED: 'Offer responded',
  AUCTION_STARTED: 'Auction started',
  AUCTION_BID_PLACED: 'Bid placed',
  AUCTION_RESOLVED: 'Auction resolved',
}
