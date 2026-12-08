import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { api } from '../api.js';
import { useCity } from '../city.jsx';
import { useFetch } from '../hooks.js';
import Poster from '../components/Poster.jsx';
import { Notice } from '../components/ui.jsx';
import { Stars, StarInput } from '../components/Stars.jsx';
import Pager from '../components/Pager.jsx';
import { usePaged } from '../hooks.js';
import { fmtMoney, fmtRuntime, fmtTime, isoDate, nextDays } from '../util.js';

export default function MovieDetail() {
  const { id } = useParams();
  const { city } = useCity();
  const days = useMemo(() => nextDays(7), []);
  const [day, setDay] = useState(days[0]);

  const movie = useFetch(() => api.get(`/movies/${id}`), [id]);
  const shows = useFetch(
    () => (city ? api.get('/shows', { movieId: id, city, date: isoDate(day) }) : Promise.resolve([])),
    [id, city, day],
  );

  const byTheater = useMemo(() => {
    const groups = new Map();
    (shows.data ?? []).forEach((s) => {
      if (!groups.has(s.theaterId)) groups.set(s.theaterId, { name: s.theaterName, list: [] });
      groups.get(s.theaterId).list.push(s);
    });
    return [...groups.values()];
  }, [shows.data]);

  if (movie.error) return <Notice>{movie.error}</Notice>;
  if (!movie.data) return <p className="empty">Loading...</p>;
  const m = movie.data;

  return (
    <>
      <section className="detail">
        <Poster movie={m} size="lg" />
        <div>
          <h1>{m.title}</h1>
          <p className="meta">{[m.language, m.genre, fmtRuntime(m.durationMinutes)].filter(Boolean).join(', ')}</p>
          {m.ratingCount > 0 ? <Stars value={m.ratingAverage} count={m.ratingCount} /> : <p className="meta">No ratings yet</p>}
          <p className="blurb">{m.description}</p>
        </div>
      </section>

      <h2>Showtimes in {city || 'your city'}</h2>
      <div className="dates" role="tablist" aria-label="Choose a date">
        {days.map((d) => (
          <button key={d.toDateString()} role="tab" aria-selected={d === day} className={d === day ? 'on' : ''} onClick={() => setDay(d)}>
            <b>{d.toLocaleDateString('en-IN', { day: 'numeric' })}</b>
            <span>{d.toLocaleDateString('en-IN', { weekday: 'short' })}</span>
          </button>
        ))}
      </div>

      <Notice>{shows.error}</Notice>
      {!shows.loading && byTheater.length === 0 && (
        <p className="empty">No shows on this day. Pick another date or change the city.</p>
      )}
      {byTheater.map((t) => (
        <section key={t.name} className="theater-row">
          <h3>{t.name}</h3>
          <div className="slots">
            {t.list.map((s) => (
              <Link key={s.id} to={`/shows/${s.id}`} className={`slot ${s.availableSeats === 0 ? 'full' : s.availableSeats < 20 ? 'low' : ''}`}>
                <b>{fmtTime(s.startTime)}</b>
                <span>{s.screenName}</span>
                <span>{s.availableSeats === 0 ? 'Sold out' : `from ${fmtMoney(s.basePrice)}`}</span>
              </Link>
            ))}
          </div>
        </section>
      ))}

      <Reviews movieId={id} onChanged={movie.reload} />
    </>
  );
}

function Reviews({ movieId, onChanged }) {
  const { user } = useAuth();
  const isCustomer = user?.role === 'USER';
  const list = usePaged((page, size) => api.get(`/movies/${movieId}/reviews`, { page, size }), [movieId], 5);
  const mine = useFetch(() => (isCustomer ? api.get(`/user/reviews/${movieId}`) : Promise.resolve(null)), [movieId, isCustomer]);
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState('');
  const [problem, setProblem] = useState('');

  useEffect(() => {
    setRating(mine.data?.review?.rating ?? 0);
    setComment(mine.data?.review?.comment ?? '');
  }, [mine.data]);

  const refresh = () => {
    list.reload();
    mine.reload();
    onChanged();
  };

  const save = async (e) => {
    e.preventDefault();
    if (!rating) return setProblem('Choose a star rating first.');
    try {
      await api.put(`/user/reviews/${movieId}`, { rating, comment });
      setProblem('');
      refresh();
    } catch (err) {
      setProblem(err.fields?.comment ?? err.message);
    }
  };

  const remove = async () => {
    await api.del(`/user/reviews/${movieId}`);
    refresh();
  };

  return (
    <section className="reviews">
      <h2>Ratings and reviews</h2>

      {isCustomer && mine.data && (mine.data.canReview ? (
        <form className="form wide review-form" onSubmit={save}>
          <h3>{mine.data.review ? 'Your review' : 'Rate this movie'}</h3>
          <StarInput value={rating} onChange={setRating} />
          <textarea rows="3" maxLength="1000" placeholder="What did you think? (optional)" value={comment} onChange={(e) => setComment(e.target.value)} aria-label="Your review" />
          <Notice>{problem}</Notice>
          <div className="row-actions">
            <button className="btn primary">{mine.data.review ? 'Update review' : 'Post review'}</button>
            {mine.data.review && <button type="button" className="btn ghost" onClick={remove}>Delete</button>}
          </div>
        </form>
      ) : (
        <p className="hint">{mine.data.reason}</p>
      ))}

      {list.data?.content.length === 0 && <p className="empty">No reviews yet.</p>}
      <ul className="review-list">
        {list.data?.content.map((r) => (
          <li key={r.id}>
            <div><b>{r.author}</b> <Stars value={r.rating} /></div>
            {r.comment && <p>{r.comment}</p>}
            <small>{new Date(r.createdAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</small>
          </li>
        ))}
      </ul>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </section>
  );
}