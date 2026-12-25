import { Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import { Lights, Santa, Snow } from './festive.jsx';
import InvoicesPage from './pages/InvoicesPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import ReservationsPage from './pages/ReservationsPage.jsx';
import SessionsPage from './pages/SessionsPage.jsx';
import StationDetailPage from './pages/StationDetailPage.jsx';
import StationsPage from './pages/StationsPage.jsx';

function Private({ children }) {
  const { user, ready } = useAuth();
  const location = useLocation();
  if (!ready) return <p className="muted">Yükleniyor…</p>;
  return user ? children : <Navigate to="/login" state={{ from: location.pathname }} replace />;
}

export default function App() {
  const { user, logout } = useAuth();
  return (
    <>
      <Snow />
      <header>
        <Link to="/" className="brand">
          <Santa size={28} />
          ⚡ Smart EV Charging
        </Link>
        <nav>
          <NavLink to="/" end>
            İstasyonlar
          </NavLink>
          {user ? (
            <>
              <NavLink to="/reservations">Rezervasyonlar</NavLink>
              <NavLink to="/sessions">Şarj Oturumları</NavLink>
              <NavLink to="/invoices">Faturalar</NavLink>
              <span className="muted">{user.fullName}</span>
              <button className="secondary" onClick={logout}>
                Çıkış
              </button>
            </>
          ) : (
            <NavLink to="/login">Giriş / Kayıt</NavLink>
          )}
        </nav>
      </header>
      <Lights />
      <main>
        <Routes>
          <Route path="/" element={<StationsPage />} />
          <Route path="/stations/:id" element={<StationDetailPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/reservations" element={<Private><ReservationsPage /></Private>} />
          <Route path="/sessions" element={<Private><SessionsPage /></Private>} />
          <Route path="/invoices" element={<Private><InvoicesPage /></Private>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer>🎄 Mutlu yıllar! Yeni yılda bataryanız hep dolu olsun. 🎁</footer>
    </>
  );
}
