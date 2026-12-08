import { useState } from 'react';
import { api } from '../api.js';
import { useFetch } from '../hooks.js';
import Ticket from '../components/Ticket.jsx';
import { Notice } from '../components/ui.jsx';

export default function MyBookings() {
  const { data, error, reload } = useFetch(() => api.get('/bookings'));
  const [problem, setProblem] = useState('');

  const cancel = async (b) => {
    if (!window.confirm(`Cancel booking ${b.reference}?`)) return;
    try {
      await api.post(`/bookings/${b.id}/cancel`);
      setProblem('');
      reload();
    } catch (e) {
      setProblem(e.message);
    }
  };

  return (
    <>
      <h1>My tickets</h1>
      <Notice>{error || problem}</Notice>
      {data?.length === 0 && <p className="empty">No bookings yet. Pick a movie and your tickets will show up here.</p>}
      <div className="tickets">
        {data?.map((b) => (
          <Ticket
            key={b.id}
            booking={b}
            actions={(b.status === 'CONFIRMED' || b.status === 'PENDING') && (
              <button className="btn ghost small" onClick={() => cancel(b)}>Cancel booking</button>
            )}
          />
        ))}
      </div>
    </>
  );
}
