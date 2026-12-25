import { useState } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Alert } from '../components.jsx';
import { Santa } from '../festive.jsx';
import { useAction } from '../hooks.js';

export default function LoginPage() {
  const { user, accept } = useAuth();
  const location = useLocation();
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState({ email: '', password: '', fullName: '' });
  const { busy, error, run } = useAction();

  if (user) return <Navigate to={location.state?.from ?? '/'} replace />;

  const isRegister = mode === 'register';
  const field = (name) => ({
    value: form[name],
    onChange: (e) => setForm({ ...form, [name]: e.target.value }),
    required: true,
  });

  const submit = (e) => {
    e.preventDefault();
    run(async () => {
      const body = isRegister ? form : { email: form.email, password: form.password };
      accept(await (isRegister ? api.register(body) : api.login(body)));
    });
  };

  return (
    <form className="card narrow" onSubmit={submit}>
      <Santa size={72} className="center" />
      <h1>{isRegister ? 'Kayıt ol' : 'Giriş yap'}</h1>
      {isRegister && (
        <label>
          Ad soyad
          <input {...field('fullName')} maxLength={100} autoComplete="name" />
        </label>
      )}
      <label>
        E-posta
        <input type="email" {...field('email')} autoComplete="email" />
      </label>
      <label>
        Parola
        <input
          type="password"
          {...field('password')}
          minLength={isRegister ? 8 : undefined}
          maxLength={72}
          autoComplete={isRegister ? 'new-password' : 'current-password'}
        />
      </label>
      <Alert error={error} />
      <button disabled={busy}>{isRegister ? 'Kayıt ol' : 'Giriş yap'}</button>
      <button type="button" className="link" onClick={() => setMode(isRegister ? 'login' : 'register')}>
        {isRegister ? 'Hesabım var, giriş yap' : 'Hesabın yok mu? Kayıt ol'}
      </button>
    </form>
  );
}
