import { useState } from 'react';
import { api } from '../api.js';
import { useFetch, usePaged } from '../hooks.js';
import Pager from '../components/Pager.jsx';
import { Field, Notice, StatusPill, Tabs } from '../components/ui.jsx';
import { fmtDate, fmtMoney, fmtTime } from '../util.js';

export default function OwnerDashboard() {
  return (
    <>
      <h1>Theater console</h1>
      <Tabs tabs={['Analytics', 'Theaters', 'Screens', 'Shows', 'Snack menu', 'Bookings', 'Check-in']}>
        {(tab) => ({
          Analytics: <Analytics />, Theaters: <Theaters />, Screens: <Screens />, Shows: <Shows />,
          'Snack menu': <SnackMenu />, Bookings: <Bookings />, 'Check-in': <CheckIn />,
        })[tab]}
      </Tabs>
    </>
  );
}

/** Submit a form to the API, show the server's message, reset on success. */
function useSubmit(action, onDone) {
  const [problem, setProblem] = useState({ message: '', fields: {} });
  const submit = async (e) => {
    e.preventDefault();
    const form = e.currentTarget;
    try {
      await action(Object.fromEntries(new FormData(form)));
      form.reset();
      setProblem({ message: '', fields: {} });
      onDone();
    } catch (err) {
      setProblem({ message: err.message, fields: err.fields ?? {} });
    }
  };
  return { submit, problem };
}

// ---------- analytics ----------

function Analytics() {
  const [days, setDays] = useState(30);
  const { data, error } = useFetch(() => api.get('/owner/analytics/summary', { days }), [days]);
  const max = Math.max(1, ...(data?.daily ?? []).map((d) => Number(d.revenue)));
  const step = Math.ceil((data?.daily.length ?? 1) / 8);

  return (
    <>
      <div className="filters">
        <label>Period{' '}
          <select value={days} onChange={(e) => setDays(Number(e.target.value))}>
            <option value={7}>Last 7 days</option>
            <option value={30}>Last 30 days</option>
            <option value={90}>Last 90 days</option>
          </select>
        </label>
      </div>
      <Notice>{error}</Notice>
      {data && (
        <>
          <dl className="stats">
            <div><dt>Revenue</dt><dd>{fmtMoney(data.revenue)}</dd></div>
            <div><dt>Tickets sold</dt><dd>{data.tickets}</dd></div>
            <div><dt>Bookings</dt><dd>{data.bookings}</dd></div>
            <div><dt>Average order</dt><dd>{fmtMoney(data.averageOrder)}</dd></div>
            <div><dt>Snack sales</dt><dd>{fmtMoney(data.foodRevenue)}</dd></div>
            <div><dt>Discounts given</dt><dd>{fmtMoney(data.discountsGiven)}</dd></div>
          </dl>

          <h2>Revenue by day</h2>
          <div className="chart" role="img" aria-label="Bar chart of daily revenue">
            {data.daily.map((d, i) => (
              <div className="bar-col" key={d.date} title={`${d.date}: ${fmtMoney(d.revenue)}, ${d.tickets} tickets`}>
                <div className="bar" style={{ height: `${Math.max(2, (Number(d.revenue) / max) * 100)}%` }} />
                <span>{i % step === 0 ? new Date(d.date).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }) : ''}</span>
              </div>
            ))}
          </div>

          <div className="two-col">
            <div>
              <h2>Top movies</h2>
              <RankTable rows={data.topMovies} empty="No sales in this period." />
            </div>
            <div>
              <h2>By theater</h2>
              <RankTable rows={data.byTheater} empty="No sales in this period." />
            </div>
          </div>
        </>
      )}
    </>
  );
}

function RankTable({ rows, empty }) {
  if (rows.length === 0) return <p className="empty">{empty}</p>;
  return (
    <div className="table-wrap">
      <table>
        <thead><tr><th>Name</th><th>Tickets</th><th>Revenue</th></tr></thead>
        <tbody>
          {rows.map((r) => <tr key={r.name}><td>{r.name}</td><td>{r.tickets}</td><td>{fmtMoney(r.revenue)}</td></tr>)}
        </tbody>
      </table>
    </div>
  );
}

// ---------- theaters, screens ----------

function Theaters() {
  const { data, error, reload } = useFetch(() => api.get('/owner/theaters'));
  const { submit, problem } = useSubmit((f) => api.post('/owner/theaters', f), reload);
  return (
    <>
      <form className="form wide" onSubmit={submit}>
        <h2>Register a theater</h2>
        <p className="hint">An admin reviews every new theater before it can list shows.</p>
        <Notice>{problem.message}</Notice>
        <div className="form-grid">
          <Field label="Theater name" error={problem.fields.name}><input name="name" required /></Field>
          <Field label="City" error={problem.fields.city}><input name="city" required /></Field>
        </div>
        <Field label="Address" error={problem.fields.address}><input name="address" required /></Field>
        <button className="btn primary">Submit for approval</button>
      </form>
      <Notice>{error}</Notice>
      {data?.length === 0 && <p className="empty">You have not registered a theater yet.</p>}
      <div className="table-wrap">
        <table>
          <thead><tr><th>Theater</th><th>City</th><th>Status</th></tr></thead>
          <tbody>
            {data?.map((t) => (
              <tr key={t.id}><td>{t.name}<small>{t.address}</small></td><td>{t.city}</td><td><StatusPill value={t.status} /></td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function Screens() {
  const theaters = useFetch(() => api.get('/owner/theaters'));
  const screens = useFetch(() => api.get('/owner/screens'));
  const approved = (theaters.data ?? []).filter((t) => t.status === 'APPROVED');
  const [theaterId, setTheaterId] = useState('');
  const target = theaterId || approved[0]?.id;

  const { submit, problem } = useSubmit(
    (f) => api.post(`/owner/theaters/${target}/screens`, {
      name: f.name, rows: Number(f.rows), seatsPerRow: Number(f.seatsPerRow), premiumRows: Number(f.premiumRows),
    }),
    screens.reload,
  );

  return (
    <>
      {approved.length === 0 ? (
        <p className="empty">Screens can be added once one of your theaters is approved.</p>
      ) : (
        <form className="form wide" onSubmit={submit}>
          <h2>Add a screen</h2>
          <p className="hint">Seats are generated automatically. Rows are lettered from A, and the back rows are premium.</p>
          <Notice>{problem.message}</Notice>
          <div className="form-grid">
            <Field label="Theater">
              <select value={target} onChange={(e) => setTheaterId(e.target.value)}>
                {approved.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
              </select>
            </Field>
            <Field label="Screen name" error={problem.fields.name}><input name="name" placeholder="Screen 1" required /></Field>
            <Field label="Rows (1 to 26)" error={problem.fields.rows}><input name="rows" type="number" min="1" max="26" defaultValue="8" required /></Field>
            <Field label="Seats per row (1 to 30)" error={problem.fields.seatsPerRow}><input name="seatsPerRow" type="number" min="1" max="30" defaultValue="12" required /></Field>
            <Field label="Premium rows at the back"><input name="premiumRows" type="number" min="0" defaultValue="2" required /></Field>
          </div>
          <button className="btn primary">Create screen</button>
        </form>
      )}
      <div className="table-wrap">
        <table>
          <thead><tr><th>Theater</th><th>Screen</th><th>Layout</th><th>Seats</th></tr></thead>
          <tbody>
            {screens.data?.map((s) => (
              <tr key={s.id}><td>{s.theaterName}</td><td>{s.name}</td><td>{s.rows} rows of {s.seatsPerRow}</td><td>{s.capacity}</td></tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

// ---------- shows (with per-show analytics) ----------

function Shows() {
  const screens = useFetch(() => api.get('/owner/screens'));
  const movies = useFetch(() => api.get('/movies', { size: 50 }));
  const list = usePaged((page, size) => api.get('/owner/shows', { page, size }));
  const [problem, setProblem] = useState({ message: '', fields: {} });

  const schedule = async (e) => {
    e.preventDefault();
    const form = e.currentTarget;
    const f = Object.fromEntries(new FormData(form));
    try {
      await api.post('/owner/shows', {
        screenId: Number(f.screenId), movieId: Number(f.movieId), startTime: f.startTime, basePrice: Number(f.basePrice),
      });
      form.reset();
      setProblem({ message: '', fields: {} });
      list.setPage(0);
      list.reload();
    } catch (err) {
      setProblem({ message: err.message, fields: err.fields ?? {} });
    }
  };

  const cancel = async (s) => {
    if (!window.confirm(`Cancel the ${fmtTime(s.startTime)} show of ${s.movieTitle}?`)) return;
    try {
      await api.post(`/owner/shows/${s.id}/cancel`);
      list.reload();
    } catch (err) {
      setProblem({ message: err.message, fields: {} });
    }
  };

  return (
    <>
      {screens.data?.length === 0 ? (
        <p className="empty">Add a screen first, then you can schedule shows on it.</p>
      ) : (
        <form className="form wide" onSubmit={schedule}>
          <h2>Schedule a show</h2>
          <Notice>{problem.message}</Notice>
          <div className="form-grid">
            <Field label="Screen">
              <select name="screenId" required>
                {screens.data?.map((s) => <option key={s.id} value={s.id}>{s.theaterName}, {s.name}</option>)}
              </select>
            </Field>
            <Field label="Movie">
              <select name="movieId" required>
                {movies.data?.content.map((m) => <option key={m.id} value={m.id}>{m.title}</option>)}
              </select>
            </Field>
            <Field label="Start time" error={problem.fields.startTime}><input name="startTime" type="datetime-local" required /></Field>
            <Field label="Base ticket price (INR)" error={problem.fields.basePrice}><input name="basePrice" type="number" min="1" step="10" defaultValue="200" required /></Field>
          </div>
          <p className="hint">Premium seats are priced 1.5 times the base price. The end time is set from the movie runtime plus 15 minutes.</p>
          <button className="btn primary">Add show</button>
        </form>
      )}
      <Notice>{list.error}</Notice>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Movie</th><th>Where</th><th>When</th><th>Base price</th><th>Occupancy</th><th>Revenue</th><th>Status</th><th /></tr></thead>
          <tbody>
            {list.data?.content.map(({ show: s, capacity, booked, occupancyPercent, revenue }) => (
              <tr key={s.id}>
                <td>{s.movieTitle}</td><td>{s.theaterName}<small>{s.screenName}</small></td>
                <td>{fmtDate(s.startTime)}<small>{fmtTime(s.startTime)}</small></td>
                <td>{fmtMoney(s.basePrice)}</td>
                <td>
                  <div className="occupancy" role="img" aria-label={`${occupancyPercent} percent full`}><i style={{ width: `${occupancyPercent}%` }} /></div>
                  <small>{booked} of {capacity} seats ({occupancyPercent}%)</small>
                </td>
                <td>{fmtMoney(revenue)}</td>
                <td><StatusPill value={s.status} /></td>
                <td className="actions">{s.status === 'SCHEDULED' && <button className="btn ghost small" onClick={() => cancel(s)}>Cancel</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}

// ---------- snack menu ----------

function SnackMenu() {
  const theaters = useFetch(() => api.get('/owner/theaters'));
  const [chosen, setChosen] = useState('');
  const target = chosen || theaters.data?.[0]?.id;
  const menu = useFetch(() => (target ? api.get(`/owner/theaters/${target}/food`) : Promise.resolve([])), [target]);
  const { submit, problem } = useSubmit(
    (f) => api.post(`/owner/theaters/${target}/food`, {
      name: f.name, description: f.description, price: Number(f.price), veg: f.veg === 'true',
    }),
    menu.reload,
  );

  const setActive = async (item, active) => {
    await api.put(`/owner/food/${item.id}`, { name: item.name, description: item.description, price: item.price, veg: item.veg, active });
    menu.reload();
  };

  if (theaters.data?.length === 0) return <p className="empty">Register a theater first, then you can build its snack menu.</p>;
  return (
    <>
      <form className="form wide" onSubmit={submit}>
        <h2>Add a menu item</h2>
        <Notice>{problem.message}</Notice>
        <div className="form-grid">
          <Field label="Theater">
            <select value={target ?? ''} onChange={(e) => setChosen(e.target.value)}>
              {theaters.data?.map((t) => <option key={t.id} value={t.id}>{t.name}</option>)}
            </select>
          </Field>
          <Field label="Item" error={problem.fields.name}><input name="name" required placeholder="Salted popcorn" /></Field>
          <Field label="Description"><input name="description" /></Field>
          <Field label="Price in INR" error={problem.fields.price}><input name="price" type="number" min="1" required /></Field>
          <Field label="Type">
            <select name="veg" defaultValue="true"><option value="true">Vegetarian</option><option value="false">Non-vegetarian</option></select>
          </Field>
        </div>
        <button className="btn primary">Add item</button>
      </form>
      <Notice>{menu.error}</Notice>
      <div className="table-wrap">
        <table>
          <thead><tr><th>Item</th><th>Price</th><th>Status</th><th /></tr></thead>
          <tbody>
            {menu.data?.map((item) => (
              <tr key={item.id}>
                <td><span className={`veg ${item.veg ? 'yes' : 'no'}`} /> {item.name}<small>{item.description}</small></td>
                <td>{fmtMoney(item.price)}</td>
                <td><StatusPill value={item.active ? 'active' : 'removed'} /></td>
                <td className="actions"><button className="btn ghost small" onClick={() => setActive(item, !item.active)}>{item.active ? 'Remove' : 'Bring back'}</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

// ---------- bookings and check-in ----------

function Bookings() {
  const list = usePaged((page, size) => api.get('/owner/bookings', { page, size }));
  return (
    <>
      <Notice>{list.error}</Notice>
      {list.data?.content.length === 0 && <p className="empty">Confirmed bookings for your shows will appear here.</p>}
      <div className="table-wrap">
        <table>
          <thead><tr><th>Reference</th><th>Customer</th><th>Movie</th><th>Show</th><th>Seats and snacks</th><th>Amount</th><th>Entry</th></tr></thead>
          <tbody>
            {list.data?.content.map((b) => (
              <tr key={b.id}>
                <td>{b.reference}</td><td>{b.customerName}</td><td>{b.show.movieTitle}</td>
                <td>{fmtDate(b.show.startTime)}<small>{fmtTime(b.show.startTime)}, {b.show.screenName}</small></td>
                <td>{b.seats.join(', ')}<small>{b.food.map((f) => `${f.quantity} x ${f.name}`).join(', ')}</small></td>
                <td>{fmtMoney(b.totalAmount)}</td>
                <td><StatusPill value={b.checkedInAt ? 'used' : 'pending'} /></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <Pager data={list.data} page={list.page} onPage={list.setPage} />
    </>
  );
}

function CheckIn() {
  const [result, setResult] = useState(null);
  const [error, setError] = useState('');
  const submit = async (e) => {
    e.preventDefault();
    const form = e.currentTarget;
    setError('');
    setResult(null);
    try {
      setResult(await api.post('/owner/checkin', { reference: new FormData(form).get('reference') }));
      form.reset();
    } catch (err) {
      setError(err.message);
    }
  };
  return (
    <>
      <form className="form" onSubmit={submit}>
        <h2>Check a ticket in</h2>
        <p className="hint">Scan the QR code with a barcode scanner, or type the code printed under it.</p>
        <Field label="Ticket code"><input name="reference" autoFocus required placeholder="BK1A2B3C4D" autoComplete="off" /></Field>
        <button className="btn primary">Check in</button>
      </form>
      <Notice>{error}</Notice>
      {result && (
        <div className="notice success" role="status">
          <b>Welcome in, {result.customerName}.</b>{' '}
          {result.show.movieTitle} at {fmtTime(result.show.startTime)}, {result.show.screenName}. Seats {result.seats.join(', ')}.
          {result.food.length > 0 && <> Snacks to hand over: {result.food.map((f) => `${f.quantity} x ${f.name}`).join(', ')}.</>}
        </div>
      )}
    </>
  );
}
