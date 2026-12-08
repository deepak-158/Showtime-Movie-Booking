import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { useCountdown, useFetch } from '../hooks.js';
import Ticket from '../components/Ticket.jsx';
import { Notice } from '../components/ui.jsx';
import { fmtMoney } from '../util.js';

const METHODS = [
  ['UPI', 'UPI'],
  ['CARD', 'Credit or debit card'],
  ['NETBANKING', 'Net banking'],
  ['DECLINE', 'Test: declined payment'],
];

export default function Checkout() {
  const { id } = useParams();
  const fetched = useFetch(() => api.get(`/bookings/${id}`), [id]);
  const [booking, setBooking] = useState(null);
  const [method, setMethod] = useState('UPI');
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState('');
  const [couponInput, setCouponInput] = useState('');
  const [couponProblem, setCouponProblem] = useState('');
  const left = useCountdown(booking?.expiresAt);

  useEffect(() => {
    if (fetched.data) setBooking(fetched.data);
  }, [fetched.data]);

  const showId = booking?.show.id;
  const menu = useFetch(() => (showId ? api.get(`/shows/${showId}/food`) : Promise.resolve([])), [showId]);

  if (fetched.error) return <Notice>{fetched.error}</Notice>;
  if (!booking) return <p className="empty">Loading...</p>;

  const quantity = (itemName) => booking.food.find((f) => f.name === itemName)?.quantity ?? 0;

  const run = async (fn, onError) => {
    setBusy(true);
    try {
      setBooking(await fn());
    } catch (e) {
      onError(e.message);
    } finally {
      setBusy(false);
    }
  };

  const changeFood = (item, delta) => {
    const lines = (menu.data ?? [])
      .map((m) => ({ foodItemId: m.id, quantity: m.id === item.id ? Math.max(0, quantity(m.name) + delta) : quantity(m.name) }))
      .filter((l) => l.quantity > 0);
    setProblem('');
    run(() => api.put(`/bookings/${id}/food`, { items: lines }), setProblem);
  };

  const applyCoupon = (e) => {
    e.preventDefault();
    setCouponProblem('');
    run(async () => {
      const result = await api.post(`/bookings/${id}/coupon`, { code: couponInput });
      setCouponInput('');
      return result;
    }, setCouponProblem);
  };

  const pay = async () => {
    setBusy(true);
    setProblem('');
    try {
      setBooking(await api.post(`/bookings/${id}/pay`, { method }));
    } catch (e) {
      setProblem(e.message);
    } finally {
      setBusy(false);
    }
  };

  const release = () => run(() => api.post(`/bookings/${id}/cancel`), setProblem);

  if (booking.status === 'CONFIRMED') {
    return (
      <div className="narrow">
        <h1>You are going to the movies</h1>
        <p className="meta">Show the QR code at the entrance. A confirmation was sent to your email{booking.food.length ? ', and your snacks can be collected at the counter' : ''}.</p>
        <Ticket booking={booking} />
        <Link to="/" className="btn ghost">Browse more movies</Link>
      </div>
    );
  }

  const live = booking.status === 'PENDING' && left > 0;
  const mm = String(Math.floor(left / 60000)).padStart(2, '0');
  const ss = String(Math.floor((left % 60000) / 1000)).padStart(2, '0');

  return (
    <div className="narrow">
      <h1>Review and pay</h1>
      <Ticket booking={booking} />

      {live ? (
        <>
          <p className={`timer ${left < 60000 ? 'urgent' : ''}`}>Seats held for {mm}:{ss}</p>

          {menu.data?.length > 0 && (
            <section className="panel">
              <h2>Add snacks</h2>
              <ul className="menu">
                {menu.data.map((item) => (
                  <li key={item.id}>
                    <span className={`veg ${item.veg ? 'yes' : 'no'}`} title={item.veg ? 'Vegetarian' : 'Non-vegetarian'} />
                    <div>
                      <b>{item.name}</b>
                      {item.description && <small>{item.description}</small>}
                    </div>
                    <span>{fmtMoney(item.price)}</span>
                    <div className="qty">
                      <button className="btn ghost small" disabled={busy || quantity(item.name) === 0} onClick={() => changeFood(item, -1)} aria-label={`Remove one ${item.name}`}>-</button>
                      <output>{quantity(item.name)}</output>
                      <button className="btn ghost small" disabled={busy || quantity(item.name) >= 10} onClick={() => changeFood(item, 1)} aria-label={`Add one ${item.name}`}>+</button>
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <section className="panel">
            <h2>Coupon</h2>
            {booking.couponCode ? (
              <p className="coupon-applied">
                <b>{booking.couponCode}</b> applied, you save {fmtMoney(booking.discountAmount)}{' '}
                <button className="btn ghost small" disabled={busy} onClick={() => run(async () => { await api.del(`/bookings/${id}/coupon`); return api.get(`/bookings/${id}`); }, setCouponProblem)}>Remove</button>
              </p>
            ) : (
              <form className="inline-form" onSubmit={applyCoupon}>
                <input value={couponInput} onChange={(e) => setCouponInput(e.target.value)} placeholder="Enter coupon code" aria-label="Coupon code" required />
                <button className="btn ghost" disabled={busy}>Apply</button>
              </form>
            )}
            <Notice>{couponProblem}</Notice>
          </section>

          <dl className="summary">
            <div><dt>Tickets</dt><dd>{fmtMoney(booking.ticketAmount)}</dd></div>
            {Number(booking.foodAmount) > 0 && <div><dt>Snacks</dt><dd>{fmtMoney(booking.foodAmount)}</dd></div>}
            {Number(booking.discountAmount) > 0 && <div><dt>Discount</dt><dd>- {fmtMoney(booking.discountAmount)}</dd></div>}
            <div className="total"><dt>To pay</dt><dd>{fmtMoney(booking.totalAmount)}</dd></div>
          </dl>

          <fieldset className="methods">
            <legend>Payment method</legend>
            {METHODS.map(([value, label]) => (
              <label key={value}>
                <input type="radio" name="method" value={value} checked={method === value} onChange={() => setMethod(value)} />
                {label}
              </label>
            ))}
          </fieldset>
          <Notice>{problem}</Notice>
          <div className="row-actions">
            <button className="btn primary" disabled={busy} onClick={pay}>
              {busy ? 'Working...' : `Pay ${fmtMoney(booking.totalAmount)}`}
            </button>
            <button className="btn ghost" disabled={busy} onClick={release}>Release seats</button>
          </div>
        </>
      ) : (
        <>
          <Notice>
            {booking.status === 'PENDING' || booking.status === 'EXPIRED'
              ? 'The seat hold has expired and the seats were released.'
              : `This booking is ${booking.status.toLowerCase()}.`}
          </Notice>
          <Link to={`/shows/${booking.show.id}`} className="btn primary">Pick seats again</Link>
        </>
      )}
    </div>
  );
}
