export const API_BASE = import.meta.env.VITE_API_URL ?? '/api';

// The access token lives only in memory. The long-lived refresh token is an httpOnly cookie the
// page cannot read, so an XSS bug cannot steal a session that outlives the tab.
let accessToken = null;
let refreshing = null;

export const setToken = (value) => {
  accessToken = value;
};

export class ApiError extends Error {
  constructor(message, status, fields) {
    super(message);
    this.status = status;
    this.fields = fields;
  }
}

function send(path, { method = 'GET', body, form, params } = {}) {
  const query = params
    ? '?' + new URLSearchParams(Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== ''))
    : '';
  return fetch(`${API_BASE}${path}${query}`, {
    method,
    credentials: 'include',
    headers: {
      ...(body !== undefined && { 'Content-Type': 'application/json' }),
      ...(accessToken && { Authorization: `Bearer ${accessToken}` }),
    },
    body: form ?? (body !== undefined ? JSON.stringify(body) : undefined),
  });
}

/** One refresh at a time, however many requests notice the expired token together. */
export function refreshSession() {
  if (!refreshing) {
    refreshing = fetch(`${API_BASE}/auth/refresh`, { method: 'POST', credentials: 'include' })
      .then(async (res) => {
        if (!res.ok) throw new Error('no session');
        const data = await res.json();
        accessToken = data.token;
        return data.user;
      })
      .catch(() => {
        accessToken = null;
        return null;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

async function request(path, options = {}) {
  let res = await send(path, options);
  if (res.status === 401 && accessToken && !path.startsWith('/auth/')) {
    const user = await refreshSession();
    if (user) res = await send(path, options);
    else window.dispatchEvent(new Event('auth:expired'));
  }
  if (options.blob && res.ok) return res.blob();
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) {
    throw new ApiError(data?.message ?? data?.detail ?? 'Something went wrong. Please try again.', res.status, data?.errors);
  }
  return data;
}

export const api = {
  get: (path, params) => request(path, { params }),
  post: (path, body = {}) => request(path, { method: 'POST', body }),
  put: (path, body) => request(path, { method: 'PUT', body }),
  del: (path) => request(path, { method: 'DELETE' }),
  upload: (path, form) => request(path, { method: 'POST', form }),
  blob: (path) => request(path, { blob: true }),
};
