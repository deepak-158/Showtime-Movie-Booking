import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { useCity } from '../city.jsx';

export default function Navbar() {
  const { user, logout } = useAuth();
  const { city, cities, setCity } = useCity();
  const navigate = useNavigate();

  return (
    <header className="nav">
      <div className="nav-inner">
        <Link to="/" className="brand">showtime</Link>

        {user?.role === 'USER' || !user ? (
          cities.length > 0 && (
            <select className="nav-city" value={city} onChange={(e) => setCity(e.target.value)} aria-label="City">
              {cities.map((c) => <option key={c}>{c}</option>)}
            </select>
          )
        ) : null}

        <nav className="nav-links">
          {user?.role === 'USER' && <NavLink to="/bookings">My tickets</NavLink>}
          {user?.role === 'THEATER_OWNER' && <NavLink to="/owner">Theater console</NavLink>}
          {user?.role === 'ADMIN' && <NavLink to="/admin">Admin console</NavLink>}
          {user ? (
            <>
              <span className="nav-user">{user.name}</span>
              <button className="btn ghost small" onClick={async () => { await logout(); navigate('/'); }}>Log out</button>
            </>
          ) : (
            <>
              <NavLink to="/login">Log in</NavLink>
              <Link to="/register" className="btn primary small">Sign up</Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
