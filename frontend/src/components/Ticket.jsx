import { Link } from 'react-router-dom';
import { fmtDate, fmtMoney, fmtTime } from '../util.js';
import QrImage from './QrImage.jsx';
import { StatusPill } from './ui.jsx';

/** A booking drawn as a ticket stub: the perforation separates what you watch from what you show at the door. */
export default function Ticket({ booking, actions }) {
  const s = booking.show;
  return (
    <article className="ticket">
      <div className="ticket-main">
        <h3>{s.movieTitle}</h3>
        <p>{s.theaterName}, {s.city}</p>
        <p>{s.screenName}</p>
        <p className="ticket-when">{fmtDate(s.startTime)} at {fmtTime(s.startTime)}</p>
        <p className="ticket-seats">Seats {booking.seats.join(', ')}</p>
        {booking.food.length > 0 && (
          <ul className="ticket-food">
            {booking.food.map((f) => <li key={f.name}>{f.quantity} x {f.name}</li>)}
          </ul>
        )}
        {actions && <div className="ticket-actions">{actions}</div>}
      </div>
      <div className="ticket-stub">
        <StatusPill value={booking.checkedInAt ? 'used' : booking.status} />
        {booking.status === 'CONFIRMED' && <QrImage bookingId={booking.id} />}
        <strong>{booking.reference}</strong>
        <span>{fmtMoney(booking.totalAmount)}</span>
        {booking.status === 'PENDING' && <Link to={`/checkout/${booking.id}`}>Finish payment</Link>}
      </div>
    </article>
  );
}
