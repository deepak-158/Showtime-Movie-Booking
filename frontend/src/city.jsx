import { createContext, useContext, useEffect, useMemo, useState } from 'react';
import { api } from './api.js';

const CityContext = createContext({ city: '', setCity: () => {}, cities: [] });
export const useCity = () => useContext(CityContext);

export function CityProvider({ children }) {
  const [cities, setCities] = useState([]);
  const [city, setCityState] = useState(() => localStorage.getItem('city') ?? '');

  useEffect(() => {
    api
      .get('/cities')
      .then((list) => {
        setCities(list);
        setCityState((current) => (list.includes(current) ? current : (list[0] ?? '')));
      })
      .catch(() => {});
  }, []);

  const value = useMemo(
    () => ({
      city,
      cities,
      setCity: (c) => {
        localStorage.setItem('city', c);
        setCityState(c);
      },
    }),
    [city, cities],
  );
  return <CityContext.Provider value={value}>{children}</CityContext.Provider>;
}
