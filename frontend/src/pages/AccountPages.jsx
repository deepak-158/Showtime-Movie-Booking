import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Field, Notice } from '../components/ui.jsx';

export function ForgotPassword() {
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const submit = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.post('/auth/forgot-password', { email: new FormData(e.currentTarget).get('email') });
      setSent(true);
    } catch (err) {
      setError(err.message);
    }
  };
  if (sent) {
    return (
      <div className="form narrow">
        <h1>Check your inbox</h1>
        <p>If an account exists for that email, a reset link is on its way. It works for 30 minutes.</p>
        <Link to="/login" className="btn ghost">Back to log in</Link>
      </div>
    );
  }
  return (
    <form className="form narrow" onSubmit={submit}>
      <h1>Reset your password</h1>
      <Notice>{error}</Notice>
      <Field label="Email"><input name="email" type="email" autoComplete="email" required /></Field>
      <button className="btn primary">Send reset link</button>
      <p className="hint"><Link to="/login">Back to log in</Link></p>
    </form>
  );
}

export function ResetPassword() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const navigate = useNavigate();
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.post('/auth/reset-password', { token, password: new FormData(e.currentTarget).get('password') });
      setDone(true);
      setTimeout(() => navigate('/login'), 1800);
    } catch (err) {
      setError(err.fields?.password ?? err.message);
    }
  };
  if (done) {
    return <div className="form narrow"><h1>Password updated</h1><p>You can now log in with your new password.</p></div>;
  }
  return (
    <form className="form narrow" onSubmit={submit}>
      <h1>Choose a new password</h1>
      {!token && <Notice>This link is missing its token. Open the link from your email again.</Notice>}
      <Notice>{error}</Notice>
      <Field label="New password"><input name="password" type="password" minLength={8} autoComplete="new-password" required /></Field>
      <button className="btn primary" disabled={!token}>Update password</button>
    </form>
  );
}

export function VerifyEmail() {
  const [params] = useSearchParams();
  const token = params.get('token');
  const { user, reloadUser } = useAuth();
  const [state, setState] = useState({ status: 'working', message: '' });

  useEffect(() => {
    if (!token) {
      setState({ status: 'failed', message: 'This link is missing its token.' });
      return;
    }
    api.post('/auth/verify-email', { token })
      .then(async () => {
        if (user) await reloadUser();
        setState({ status: 'done', message: '' });
      })
      .catch((e) => setState({ status: 'failed', message: e.message }));
    // run once per token
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [token]);

  return (
    <div className="form narrow">
      {state.status === 'working' && <h1>Confirming your email...</h1>}
      {state.status === 'done' && (<><h1>Email confirmed</h1><p>You are all set to book tickets.</p><Link to="/" className="btn primary">Browse movies</Link></>)}
      {state.status === 'failed' && (<><h1>That did not work</h1><Notice>{state.message}</Notice><p className="hint">Log in and use "Send the link again" at the top of the page to get a fresh link.</p></>)}
    </div>
  );
}
