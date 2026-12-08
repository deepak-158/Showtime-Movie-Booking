import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { Field, Notice } from '../components/ui.jsx';
import { roleHome } from '../util.js';

function useAuthForm(action) {
  const navigate = useNavigate();
  const location = useLocation();
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFields({});
    try {
      const user = await action(Object.fromEntries(new FormData(e.currentTarget)));
      const back = user.role === 'USER' ? (location.state?.from ?? '/') : roleHome[user.role];
      navigate(back, { replace: true });
    } catch (err) {
      setError(err.message);
      setFields(err.fields ?? {});
    } finally {
      setBusy(false);
    }
  };
  return { submit, error, fields, busy };
}

export function Login() {
  const { login } = useAuth();
  const { submit, error, busy } = useAuthForm((f) => login(f.email, f.password));
  return (
    <form className="form narrow" onSubmit={submit}>
      <h1>Welcome back</h1>
      <Notice>{error}</Notice>
      <Field label="Email"><input name="email" type="email" autoComplete="email" required /></Field>
      <Field label="Password"><input name="password" type="password" autoComplete="current-password" required /></Field>
      <button className="btn primary" disabled={busy}>{busy ? 'Logging in...' : 'Log in'}</button>
      <p className="hint"><Link to="/forgot-password">Forgot your password?</Link></p>
      <p className="hint">New here? <Link to="/register">Create an account</Link></p>
      <p className="hint">Demo logins: user@showtime.dev / User@123, owner@showtime.dev / Owner@123, admin@showtime.dev / Admin@123</p>
    </form>
  );
}

export function Register() {
  const { register } = useAuth();
  const { submit, error, fields, busy } = useAuthForm((f) => register(f));
  return (
    <form className="form narrow" onSubmit={submit}>
      <h1>Create your account</h1>
      <Notice>{error}</Notice>
      <Field label="I want to" error={fields.role}>
        <select name="role" defaultValue="USER">
          <option value="USER">Book movie tickets</option>
          <option value="THEATER_OWNER">List my theater and shows</option>
        </select>
      </Field>
      <Field label="Full name" error={fields.name}><input name="name" autoComplete="name" required /></Field>
      <Field label="Email" error={fields.email}><input name="email" type="email" autoComplete="email" required /></Field>
      <Field label="Mobile number (optional, for SMS tickets)" error={fields.phone}><input name="phone" type="tel" autoComplete="tel" placeholder="+919876543210" /></Field>
      <Field label="Password" error={fields.password}><input name="password" type="password" minLength={8} autoComplete="new-password" required /></Field>
      <button className="btn primary" disabled={busy}>{busy ? 'Creating...' : 'Create account'}</button>
      <p className="hint">Already registered? <Link to="/login">Log in</Link></p>
    </form>
  );
}
