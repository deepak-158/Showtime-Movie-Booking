import { useState } from 'react';

export const Notice = ({ kind = 'error', children }) =>
  children ? <p className={`notice ${kind}`} role={kind === 'error' ? 'alert' : 'status'}>{children}</p> : null;

export function Field({ label, error, children }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {error && <em>{error}</em>}
    </label>
  );
}

export function Tabs({ tabs, children }) {
  const [active, setActive] = useState(tabs[0]);
  return (
    <>
      <div className="tabs" role="tablist">
        {tabs.map((t) => (
          <button key={t} role="tab" aria-selected={active === t} className={active === t ? 'on' : ''} onClick={() => setActive(t)}>
            {t}
          </button>
        ))}
      </div>
      {children(active)}
    </>
  );
}

export const StatusPill = ({ value }) => <span className={`pill ${String(value).toLowerCase()}`}>{String(value).replace('_', ' ').toLowerCase()}</span>;
