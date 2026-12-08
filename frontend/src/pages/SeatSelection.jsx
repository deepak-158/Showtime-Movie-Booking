import { useEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { API_BASE, api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { useFetch } from '../hooks.js';
import { Notice } from '../components/ui.jsx';
import { fmtDate, fmtMoney, fmtTime } from '../util.js';

export default function SeatSelection() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const { data, error, reload } = useFetch(() => api.get(`/shows/${id}/seats`), [id]);
  const [seats, setSeats] = useState([]);
  const [picked, setPicked] = useState([]);
  const [problem, setProblem] = useState('');
  const [busy, setBusy] = useState(false);
  const [live, setLive] = useState(false);

  useEffect(() => {
    if (data) setSeats(data.seats);
  }, [data]);

  // Live updates: other people's holds and purchases appear here without a reload.
  useEffect(() => {
    const stream = new EventSource(`${API_BASE}/shows/${id}/seats/stream`);
    stream.addEventListener('ready', () => setLive(true));
    stream.addEventListener('seats', (event) => {
      const update = JSON.parse(event.data);
      if (update.refresh || !update.changes) {
        reload();
        return;
      }
      const byId = new Map(update.changes.map((c) => [c.id, c.status]));
      setSeats((current) => current.map((s) => (byId.has(s.id) ? { ...s, status: byId.get(s.id) } : s)));
      setPicked((current) => {
        const stillFree = current.filter((seatId) => !byId.has(seatId) || byId.get(seatId) === 'AVAILABLE');
        if (stillFree.length !== current.length) setProblem('Someone just took a seat you picked. Please choose another.');
        return stillFree;
      });
    });
    stream.onerror = () => setLive(false);
    return () => stream.close();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const rows = useMemo(() => {
    const map = new Map();
    seats.forEach((s) => {
      if (!map.has(s.row)) map.set(s.row, []);
      map.get(s.row).push(s);
    });
    return [...map.entries()];
  }, [seats]);

  if (error) return <Notice>{error}</Notice>;
  if (!data) return <p className="empty">Loading seats...</p>;

  const { show, maxSeats, holdMinutes } = data;
  const chosen = seats.filter((s) => picked.includes(s.id));
  const total = chosen.reduce((sum, s) => sum + Number(s.price), 0);
  const prices = [...new Set(seats.map((s) => Number(s.price)))].sort((a, b) => a - b);

  const toggle = (seat) => {
    setProblem('');
    setPicked((cur) => {
      if (cur.includes(seat.id)) return cur.filter((x) => x !== seat.id);
      if (cur.length >= maxSeats) {
        setProblem(`You can pick up to ${maxSeats} seats.`);
        return cur;
      }
      return [...cur, seat.id];
    });
  };

  const hold = async () => {
    if (!user) return navigate('/login', { state: { from: location.pathname } });
    setBusy(true);
    setProblem('');
    try {
      const booking = await api.post('/bookings', { showId: show.id, showSeatIds: picked });
      navigate(`/checkout/${booking.id}`);
    } catch (e) {
      setProblem(e.message);
      setPicked([]);
      reload();
    } finally {
      setBusy(false);
    }
  };

  const canBook = !user || user.role === 'USER';

  return (
    <div className="seat-page">
      <header className="seat-head">
        <h1>{show.movieTitle}</h1>
        <p>{show.theaterName}, {show.screenName}. {fmtDate(show.startTime)} at {fmtTime(show.startTime)}</p>
        <p className={`live ${live ? 'on' : ''}`}>{live ? 'Seat map is live' : 'Reconnecting to live updates...'}</p>
      </header>

      <div className="screen-wrap"><div className="screen">Screen this way</div></div>

      <div className="seat-map" role="group" aria-label="Seat map">
        {rows.map(([row, list]) => {
          const half = Math.ceil(list.length / 2);
          return (
            <div className="seat-row" key={row}>
              <span className="row-label">{row}</span>
              {list.map((s) => (
                <button
                  key={s.id}
                  className={`seat ${s.type.toLowerCase()} ${s.status.toLowerCase()} ${picked.includes(s.id) ? 'picked' : ''} ${s.number === half ? 'aisle' : ''}`}
                  disabled={s.status !== 'AVAILABLE' || !canBook}
                  onClick={() => toggle(s)}
                  aria-label={`Seat ${row}${s.number}, ${fmtMoney(s.price)}, ${s.status.toLowerCase()}`}
                  aria-pressed={picked.includes(s.id)}
                >
                  {s.number}
                </button>
              ))}
            </div>
          );
        })}
      </div>

      <ul className="legend">
        <li><i className="seat regular" /> Available {prices[0] && fmtMoney(prices[0])}</li>
        {prices.length > 1 && <li><i className="seat premium" /> Premium {fmtMoney(prices[prices.length - 1])}</li>}
        <li><i className="seat picked" /> Your pick</li>
        <li><i className="seat booked" /> Taken</li>
        <li><i className="seat locked" /> Held by someone</li>
      </ul>

      <Notice>{problem}</Notice>
      {!canBook && <Notice kind="info">Only customer accounts can book tickets.</Notice>}

      <footer className="seat-bar">
        <div>
          <strong>{chosen.length ? chosen.map((s) => `${s.row}${s.number}`).join(', ') : 'No seats selected'}</strong>
          <span>{chosen.length ? fmtMoney(total) : `Seats are held for ${holdMinutes} minutes once you continue`}</span>
        </div>
        <button className="btn primary" disabled={busy || (user && !chosen.length) || !canBook} onClick={hold}>
          {user ? (busy ? 'Holding seats...' : 'Continue to payment') : 'Log in to book'}
        </button>
      </footer>
    </div>
  );
}
