import { useState } from 'react';
import { Route, Routes } from 'react-router-dom';
import { api } from './api.js';
import { useAuth } from './auth.jsx';
import Navbar from './components/Navbar.jsx';
import Protected from './components/Protected.jsx';
import Home from './pages/Home.jsx';
import MovieDetail from './pages/MovieDetail.jsx';
import SeatSelection from './pages/SeatSelection.jsx';
import Checkout from './pages/Checkout.jsx';
import MyBookings from './pages/MyBookings.jsx';
import { Login, Register } from './pages/AuthPages.jsx';
import { ForgotPassword, ResetPassword, VerifyEmail } from './pages/AccountPages.jsx';
import AdminDashboard from './pages/AdminDashboard.jsx';
import OwnerDashboard from './pages/OwnerDashboard.jsx';

function VerifyBanner() {
  const { user } = useAuth();
  const [state, setState] = useState('idle');
  if (!user || user.emailVerified || user.role === 'ADMIN') return null;
  const resend = async () => {
    setState('sending');
    try {
      await api.post('/auth/resend-verification');
      setState('sent');
    } catch {
      setState('failed');
    }
  };
  return (
    <div className="banner" role="status">
      <span>
        {state === 'sent' ? 'A new link is on its way. Check your inbox.' : 'Please confirm your email address. We sent you a link when you signed up.'}
      </span>
      {state !== 'sent' && (
        <button className="btn ghost small" onClick={resend} disabled={state === 'sending'}>
          {state === 'failed' ? 'Try again' : 'Send the link again'}
        </button>
      )}
    </div>
  );
}

export default function App() {
  const { ready } = useAuth();
  if (!ready) return <p className="empty page">Loading...</p>;
  return (
    <>
      <Navbar />
      <VerifyBanner />
      <main className="page">
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/movies/:id" element={<MovieDetail />} />
          <Route path="/shows/:id" element={<SeatSelection />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/forgot-password" element={<ForgotPassword />} />
          <Route path="/reset-password" element={<ResetPassword />} />
          <Route path="/verify-email" element={<VerifyEmail />} />
          <Route path="/checkout/:id" element={<Protected roles={['USER']}><Checkout /></Protected>} />
          <Route path="/bookings" element={<Protected roles={['USER']}><MyBookings /></Protected>} />
          <Route path="/admin" element={<Protected roles={['ADMIN']}><AdminDashboard /></Protected>} />
          <Route path="/owner" element={<Protected roles={['THEATER_OWNER']}><OwnerDashboard /></Protected>} />
          <Route path="*" element={<p className="empty">That page does not exist.</p>} />
        </Routes>
      </main>
    </>
  );
}
