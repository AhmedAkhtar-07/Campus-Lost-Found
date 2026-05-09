import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import { AuthProvider } from './context/AuthContext'
import RequireAuth from './components/RequireAuth'
import Login from './pages/Login'
import Register from './pages/Register'
import ForgotPassword from './pages/ForgotPassword'
import Home from './pages/Home'
import Browse from './pages/Browse'
import ReportNew from './pages/ReportNew'
import ReportDetail from './pages/ReportDetail'
import ReportEdit from './pages/ReportEdit'
import MyReports from './pages/MyReports'
import ClaimNew from './pages/ClaimNew'
import ClaimDetail from './pages/ClaimDetail'
import MyClaims from './pages/MyClaims'
import BarterMarket from './pages/BarterMarket'
import BarterNew from './pages/BarterNew'
import BarterDetail from './pages/BarterDetail'
import BarterEdit from './pages/BarterEdit'
import MyBarter from './pages/MyBarter'
import AuctionMarket from './pages/AuctionMarket'
import AuctionDetail from './pages/AuctionDetail'
import MyAuctions from './pages/MyAuctions'
import Notifications from './pages/Notifications'
import Activity from './pages/Activity'
import Profile from './pages/Profile'
import AdminModeration from './pages/admin/AdminModeration'
import AdminUsers from './pages/admin/AdminUsers'
import AdminUserDetail from './pages/admin/AdminUserDetail'
import AdminAnalytics from './pages/admin/AdminAnalytics'
import AdminAuditLog from './pages/admin/AdminAuditLog'

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <div className="app-frame">
          <Routes>
            <Route path="/login" element={<Login />} />
            <Route path="/register" element={<Register />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />

            <Route path="/" element={<RequireAuth><Home /></RequireAuth>} />
            <Route path="/browse" element={<RequireAuth><Browse /></RequireAuth>} />
            <Route path="/reports/:id" element={<RequireAuth><ReportDetail /></RequireAuth>} />
            <Route path="/barter" element={<RequireAuth><BarterMarket /></RequireAuth>} />
            <Route path="/barter/:id" element={<RequireAuth><BarterDetail /></RequireAuth>} />
            <Route path="/auctions" element={<RequireAuth><AuctionMarket /></RequireAuth>} />
            <Route path="/auctions/:id" element={<RequireAuth><AuctionDetail /></RequireAuth>} />
            <Route path="/notifications" element={<RequireAuth><Notifications /></RequireAuth>} />
            <Route path="/profile" element={<RequireAuth><Profile /></RequireAuth>} />
            <Route path="/me/activity" element={<RequireAuth role="STUDENT"><Activity /></RequireAuth>} />

            {/* Student-only routes */}
            <Route path="/reports/new" element={<RequireAuth role="STUDENT"><ReportNew /></RequireAuth>} />
            <Route path="/reports/:id/edit" element={<RequireAuth role="STUDENT"><ReportEdit /></RequireAuth>} />
            <Route path="/reports/:id/claim" element={<RequireAuth role="STUDENT"><ClaimNew /></RequireAuth>} />
            <Route path="/me/reports" element={<RequireAuth role="STUDENT"><MyReports /></RequireAuth>} />
            <Route path="/me/claims" element={<RequireAuth role="STUDENT"><MyClaims /></RequireAuth>} />
            <Route path="/claims/:id" element={<RequireAuth role="STUDENT"><ClaimDetail /></RequireAuth>} />
            <Route path="/barter/new" element={<RequireAuth role="STUDENT"><BarterNew /></RequireAuth>} />
            <Route path="/barter/:id/edit" element={<RequireAuth role="STUDENT"><BarterEdit /></RequireAuth>} />
            <Route path="/me/barter" element={<RequireAuth role="STUDENT"><MyBarter /></RequireAuth>} />
            <Route path="/me/auctions" element={<RequireAuth role="STUDENT"><MyAuctions /></RequireAuth>} />

            {/* Admin-only routes */}
            <Route path="/admin/moderation" element={<RequireAuth role="ADMIN"><AdminModeration /></RequireAuth>} />
            <Route path="/admin/users" element={<RequireAuth role="ADMIN"><AdminUsers /></RequireAuth>} />
            <Route path="/admin/users/:id" element={<RequireAuth role="ADMIN"><AdminUserDetail /></RequireAuth>} />
            <Route path="/admin/analytics" element={<RequireAuth role="ADMIN"><AdminAnalytics /></RequireAuth>} />
            <Route path="/admin/audit" element={<RequireAuth role="ADMIN"><AdminAuditLog /></RequireAuth>} />

            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </div>
      </BrowserRouter>
    </AuthProvider>
  )
}
