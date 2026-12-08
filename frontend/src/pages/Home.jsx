import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { useCity } from '../city.jsx';
import { useFetch } from '../hooks.js';
import Poster from '../components/Poster.jsx';
import { Notice } from '../components/ui.jsx';
import { Stars } from '../components/Stars.jsx';
import { fmtRuntime } from '../util.js';

export default function Home() {
  const { city, cities, setCity } = useCity();
  const [q, setQ] = useState('');
  const { data, loading, error } = useFetch(() => api.get('/movies', { q, size: 24 }), [q]);

  return (
    <>
      <section className="hero">
        <h1>
          Now showing in{' '}
          {cities.length > 0 ? (
            <select value={city} onChange={(e) => setCity(e.target.value)} aria-label="Choose your city">
              {cities.map((c) => <option key={c}>{c}</option>)}
            </select>
          ) : (
            'your city'
          )}
        </h1>
        <input
          className="search"
          type="search"
          placeholder="Search movies by title"
          value={q}
          onChange={(e) => setQ(e.target.value)}
          aria-label="Search movies"
        />
      </section>

      <Notice>{error}</Notice>
      {loading && !data && <p className="empty">Loading movies...</p>}
      {data && data.content.length === 0 && <p className="empty">No movies match "{q}". Try a shorter title.</p>}

      <div className="grid">
        {data?.content.map((m) => (
          <Link key={m.id} to={`/movies/${m.id}`} className="card">
            <Poster movie={m} />
            <h3>{m.title}</h3>
            <p>{[m.language, m.genre, fmtRuntime(m.durationMinutes)].filter(Boolean).join(', ')}</p>
            {m.ratingCount > 0 && <Stars value={m.ratingAverage} count={m.ratingCount} />}
          </Link>
        ))}
      </div>
    </>
  );
}
