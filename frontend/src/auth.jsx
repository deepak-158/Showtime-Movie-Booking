import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, refreshSession, setToken } from './api.js';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(false);

  // On first load, trade the refresh cookie for an access token to restore the session.
  useEffect(() => {
    let live = true;
    refreshSession().then((restored) => {
      if (live) {
        setUser(restored);
        setReady(true);
      }
    });
    return () => {
      live = false;
    };
  }, []);

  const clear = useCallback(() => {
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    window.addEventListener('auth:expired', clear);
    return () => window.removeEventListener('auth:expired', clear);
  }, [clear]);

  const value = useMemo(() => {
    const accept = (res) => {
      setToken(res.token);
      setUser(res.user);
      return res.user;
    };
    return {
      user,
      ready,
      login: async (email, password) => accept(await api.post('/auth/login', { email, password })),
      register: async (form) => accept(await api.post('/auth/register', form)),
      logout: async () => {
        try {
          await api.post('/auth/logout');
        } finally {
          clear();
        }
      },
      reloadUser: async () => setUser(await api.get('/auth/me')),
    };
  }, [user, ready, clear]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
