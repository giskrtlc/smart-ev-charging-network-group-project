import { statusLabel } from './format.js';

export const Alert = ({ error }) =>
  error ? (
    <p className="alert" role="alert">
      {error.message}
    </p>
  ) : null;

export const Badge = ({ status }) => <span className={`badge ${status}`}>{statusLabel[status] ?? status}</span>;

export const Loading = ({ loading }) => (loading ? <p className="muted">Yükleniyor…</p> : null);
