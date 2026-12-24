import { createContext, useContext, useEffect, useState } from 'react';
import { api, setUnauthorizedHandler, tokenStore } from './api.js';

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(!tokenStore.get());

  const logout = () => {
    tokenStore.clear();
    setUser(null);
  };

  const accept = ({ accessToken, user: account }) => {
    tokenStore.set(accessToken);
    setUser(account);
  };

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (tokenStore.get()) {
      api
        .me()
        .then(setUser)
        .catch(() => {})
        .finally(() => setReady(true));
    }
  }, []);

  return <AuthContext.Provider value={{ user, ready, accept, logout }}>{children}</AuthContext.Provider>;
}
