import { useRef, useState } from 'react';
import { api } from '../api.js';
import { useFetch, usePaged } from '../hooks.js';
import Pager from '../components/Pager.jsx';
import { Field, Notice, StatusPill, Tabs } from '../components/ui.jsx';
import { fmtMoney } from '../util.js';

export default function AdminDashboard() {
  return (
    <>
      <h1>Admin console</h1>
      <Tabs tabs={['Overview', 'Movies', 'Coupons', 'Theaters', 'Users']}>
        {(tab) => ({ Overview: <Overview />, Movies: <Movies />, Coupons: <Coupons />, Theaters: <Theaters />, Users: <Users /> })[tab]}
      </Tabs>
    </>
  );
}

function Overview() {
  const { data, error } = useFetch(() => api.get('/admin/stats'));
  if (error) return <Notice>{error}</Notice>;
  if (!data) return null;
  const items = [
    ['Revenue', fmtMoney(data.revenue)],
    ['Confirmed bookings', data.confirmedBookings],
    ['Users', data.users],
    ['Movies', data.movies],
    ['Theaters', data.theaters],
    ['Awaiting approval', data.pendingTheaters],
  ];
  return (
    <dl className="stats">
      {items.map(([k, v]) => (
        <div key={k}><dt>{k}</dt><dd>{v}</dd></div>
      ))}
    </dl>
  );
}

const emptyMovie = { title: '', genre: '', language: '', durationMinutes: 120, releaseDate: '', posterUrl: '', description: '' };

function Movies() {
  const [q, setQ] = useState('');
  const list = usePaged((page, size) => api.get('/admin/movies', { q, page, size }), [q]);
  const [form, setForm] = useState(emptyMovie);
  const [editing, setEditing] = useState(null);
  const [problem, setProblem] = useState({ message: '', fields: {} });
  const fileRef = useRef(null);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const save = async (e) => {
    e.preventDefault();
    const body = {
      title: form.title, genre: form.genre, language: form.language, description: form.description,
      durationMinutes: Number(form.durationMinutes), releaseDate: form.releaseDate || null,
      posterUrl: form.posterUrl && !form.posterUrl.startsWith('/api/posters/') ? form.posterUrl : null,
    };
    try {
      const saved = editing ? await api.put(`/admin/movies/${editing}`, body) : await api.post('/admin/movies', body);
      const file = fileRef.current?.files?.[0];
      if (file) {
        const data = new FormData();
        data.append('file', file);
        await api.upload(`/admin/movies/${saved.id}/poster`, data);
      }
      setForm(emptyMovie);
      setEditing(null);
      if (fileRef.current) fileRef.current.value = '';
      setProblem({ message: '', fields: {} });
      list.reload();
    } catch (err) {
      setProblem({ message: err.message, fields: err.fields ?? {} });
    }
  };

  const edit = (m) => {
    setEditing(m.id);
    setForm({ ...emptyMovie, ...Object.fromEntries(Object.entries(m).map(([k, v]) => [k, v ?? ''])) });
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const remove = async (m) => {
    if (!window.confirm(`Remove "${m.title}" from the catalogue? Existing bookings are kept.`)) return;
    await api.del(`/admin/movies/${m.id}`);
    list.reload();
  };

  return (
    <>
      <form className="form wide" onSubmit={save}>
        <h2>{editing ? 'Edit movie' : 'Add a movie'}</h2>
        <Notice>{problem.message}</Notice>
        <div className="form-grid">
          <Field label="Title" error={problem.fields.title}><input value={form.title} onChange={set('title')} required /></Field>
          <Field label="Genre"><input value={form.genre} onChange={set('genre')} /></Field>
          <Field label="Language"><input value={form.language} onChange={set('language')} /></Field>
          <Field label="Runtime in minutes" error={problem.fields.durationMinutes}><input type="number" min="30" max="400" value={form.durationMinutes} onChange={set('durationMinutes')} required /></Field>
          <Field label="Release date"><input type="date" value={form.releaseDate} onChange={set('releaseDate')} /></Field>
          <Field label="Poster image (PNG, JPEG or WebP, up to 2 MB)"><input type="file" accept="image/png,image/jpeg,image/webp" ref={fileRef} /></Field>
        </div>
        <Field label="Or poster image URL"><input value={form.posterUrl.startsWith('/api/posters/') ? '' : form.posterUrl} onChange={set('posterUrl')} placeholder={form.posterUrl.startsWith('/api/posters/') ? 'An uploaded poster is in use' : ''} /></Field>
        <Field label="Description"><textarea rows="3" value={form.description} onChange={set('description')} /></Field>
        <div className="row-actions">
          <button className="btn primary">{editing ? 'Save changes' : 'Add movie'}</button>
          {editing && <button type="button" className="btn ghost" onClick={() => { setEditing(null); setForm(emptyMovie); }}>Cancel edit</button>}
        </div>
      </form>

      <input className="search table-search" type="search" placeholder="Search movies" value={q} onChange={(e) => { setQ(e.target.value); list.setPage(0); }} aria-label="Search movies" />
      <Notice>{list.error}</Notice>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Title</th><th>Language</th><th>Genre</th><th>Runtime</th><th>Rating</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.content.map((m) => (
              <tr key={m.id}>
                <td>{m.title}</td><td>{m.language}</td><td>{m.genre}</td><td>{m.durationMinutes} min</td>
                <td>{m.ratingCount ? `${Number(m.ratingAverage).toFixed(1)} (${m.ratingCount})` : 'None'}</td>
                <td><StatusPill value={m.active ? 'active' : 'removed'} /></td>
                <td className="actions">
                  <button className="btn ghost small" onClick={() => edit(m)}>Edit</button>
                  {m.active && <button className="btn ghost small" onClick={() => remove(m)}>Remove</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}

function Coupons() {
  const list = usePaged((page, size) => api.get('/admin/coupons', { page, size }));
  const [problem, setProblem] = useState({ message: '', fields: {} });
  const [type, setType] = useState('PERCENT');

  const create = async (e) => {
    e.preventDefault();
    const form = e.currentTarget;
    const f = Object.fromEntries(new FormData(form));
    try {
      await api.post('/admin/coupons', {
        code: f.code, description: f.description, type: f.type, value: Number(f.value),
        maxDiscount: f.maxDiscount ? Number(f.maxDiscount) : null,
        minAmount: f.minAmount ? Number(f.minAmount) : 0,
        validFrom: f.validFrom, validTo: f.validTo,
        usageLimit: f.usageLimit ? Number(f.usageLimit) : null,
      });
      form.reset();
      setProblem({ message: '', fields: {} });
      list.reload();
    } catch (err) {
      setProblem({ message: err.message, fields: err.fields ?? {} });
    }
  };

  const toggle = async (c) => {
    await api.put(`/admin/coupons/${c.id}/active`, { active: !c.active });
    list.reload();
  };

  const today = new Date().toISOString().slice(0, 10);
  return (
    <>
      <form className="form wide" onSubmit={create}>
        <h2>Create a coupon</h2>
        <p className="hint">Discounts apply to the ticket amount. Each customer can use a coupon once.</p>
        <Notice>{problem.message}</Notice>
        <div className="form-grid">
          <Field label="Code" error={problem.fields.code}><input name="code" required placeholder="FIRST100" /></Field>
          <Field label="Description"><input name="description" /></Field>
          <Field label="Type">
            <select name="type" value={type} onChange={(e) => setType(e.target.value)}>
              <option value="PERCENT">Percentage off</option>
              <option value="FLAT">Flat amount off</option>
            </select>
          </Field>
          <Field label={type === 'PERCENT' ? 'Percent (1 to 100)' : 'Amount in INR'} error={problem.fields.value}><input name="value" type="number" min="1" step="1" required /></Field>
          {type === 'PERCENT' && <Field label="Maximum discount in INR"><input name="maxDiscount" type="number" min="1" /></Field>}
          <Field label="Minimum ticket amount in INR"><input name="minAmount" type="number" min="0" defaultValue="0" /></Field>
          <Field label="Valid from"><input name="validFrom" type="date" defaultValue={today} required /></Field>
          <Field label="Valid until" error={problem.fields.validTo}><input name="validTo" type="date" required /></Field>
          <Field label="Total uses (blank for unlimited)"><input name="usageLimit" type="number" min="1" /></Field>
        </div>
        <button className="btn primary">Create coupon</button>
      </form>

      <Notice>{list.error}</Notice>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Code</th><th>Offer</th><th>Valid</th><th>Used</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.content.map((c) => (
              <tr key={c.id}>
                <td><b>{c.code}</b><small>{c.description}</small></td>
                <td>{c.type === 'PERCENT' ? `${c.value}% off${c.maxDiscount ? `, up to ${fmtMoney(c.maxDiscount)}` : ''}` : `${fmtMoney(c.value)} off`}<small>Minimum {fmtMoney(c.minAmount)}</small></td>
                <td>{c.validFrom} to {c.validTo}</td>
                <td>{c.usedCount}{c.usageLimit ? ` of ${c.usageLimit}` : ''}</td>
                <td><StatusPill value={c.active ? 'active' : 'disabled'} /></td>
                <td className="actions"><button className="btn ghost small" onClick={() => toggle(c)}>{c.active ? 'Disable' : 'Enable'}</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}

function Theaters() {
  const [status, setStatus] = useState('');
  const list = usePaged((page, size) => api.get('/admin/theaters', { status, page, size }), [status]);
  const decide = async (t, decision) => {
    await api.post(`/admin/theaters/${t.id}/${decision}`);
    list.reload();
  };
  return (
    <>
      <div className="filters">
        <label>Show{' '}
          <select value={status} onChange={(e) => { setStatus(e.target.value); list.setPage(0); }}>
            <option value="">All theaters</option>
            <option value="PENDING">Awaiting approval</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
          </select>
        </label>
      </div>
      <Notice>{list.error}</Notice>
      {list.data?.content.length === 0 && <p className="empty">Nothing here.</p>}
      <div className="table-wrap">
        <table>
          <thead><tr><th>Theater</th><th>City</th><th>Owner</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.content.map((t) => (
              <tr key={t.id}>
                <td>{t.name}<small>{t.address}</small></td>
                <td>{t.city}</td>
                <td>{t.ownerName}<small>{t.ownerEmail}</small></td>
                <td><StatusPill value={t.status} /></td>
                <td className="actions">
                  {t.status !== 'APPROVED' && <button className="btn primary small" onClick={() => decide(t, 'approve')}>Approve</button>}
                  {t.status !== 'REJECTED' && <button className="btn ghost small" onClick={() => decide(t, 'reject')}>Reject</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}

function Users() {
  const [q, setQ] = useState('');
  const list = usePaged((page, size) => api.get('/admin/users', { q, page, size }), [q]);
  const [problem, setProblem] = useState('');
  const toggle = async (u) => {
    try {
      await api.put(`/admin/users/${u.id}/enabled`, { enabled: !u.enabled });
      setProblem('');
      list.reload();
    } catch (e) {
      setProblem(e.message);
    }
  };
  return (
    <>
      <input className="search table-search" type="search" placeholder="Search by name or email" value={q} onChange={(e) => { setQ(e.target.value); list.setPage(0); }} aria-label="Search users" />
      <Notice>{list.error || problem}</Notice>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.content.map((u) => (
              <tr key={u.id}>
                <td>{u.name}</td>
                <td>{u.email}<small>{u.emailVerified ? 'Verified' : 'Not verified'}</small></td>
                <td>{u.role.replace('_', ' ').toLowerCase()}</td>
                <td><StatusPill value={u.enabled ? 'active' : 'disabled'} /></td>
                <td className="actions">
                  {u.role !== 'ADMIN' && <button className="btn ghost small" onClick={() => toggle(u)}>{u.enabled ? 'Disable' : 'Enable'}</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}
