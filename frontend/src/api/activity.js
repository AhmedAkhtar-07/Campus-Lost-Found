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

// UC-23: which top-level tab each kind belongs to.
export const ACTIVITY_TAB = {
  REPORT_POSTED: 'lostfound',
  REPORT_RESOLVED: 'lostfound',
  CLAIM_SUBMITTED: 'lostfound',
  CLAIM_ANSWERED: 'lostfound',
  CLAIM_RECEIVED: 'lostfound',
  CLAIM_RESPONDED: 'lostfound',
  OFFER_SUBMITTED: 'barter',
  OFFER_ANSWERED: 'barter',
  OFFER_RECEIVED: 'barter',
  OFFER_RESPONDED: 'barter',
  AUCTION_STARTED: 'auctions',
  AUCTION_BID_PLACED: 'auctions',
  AUCTION_RESOLVED: 'auctions',
}
