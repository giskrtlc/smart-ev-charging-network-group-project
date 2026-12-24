import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Alert, Badge, Loading } from '../components.jsx';
import { dateTime, duration } from '../format.js';
import { useAction, useLoad } from '../hooks.js';

function Elapsed({ since }) {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  return <span>{duration(Math.max(0, (now - new Date(since).getTime()) / 1000))} (gerçek süre)</span>;
}

export default function SessionsPage() {
  const { data, error, loading, reload } = useLoad(() => api.sessions(), [], 5000);
  const action = useAction();

  const stop = (id) =>
    action.run(async () => {
      await api.stopSession(id);
      await reload();
    });

  return (
    <>
      <h1>Şarj oturumlarım</h1>
      <p className="muted">
        Şarj simülasyonu hızlandırılmıştır: varsayılan ayarda 1 gerçek saniye, 1 dakikalık şarja karşılık gelir.
      </p>
      <Alert error={action.error ?? error} />
      <Loading loading={loading} />
      {data?.length === 0 && (
        <p className="muted">
          Henüz oturum yok. <Link to="/reservations">Rezervasyonlarınızdan</Link> şarj başlatabilirsiniz.
        </p>
      )}
      {data?.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>İstasyon</th>
                <th>Başlangıç</th>
                <th>Bitiş</th>
                <th>Süre (simüle)</th>
                <th>Enerji</th>
                <th>Durum</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {data.map((s) => (
                <tr key={s.id}>
                  <td>
                    {s.stationName} · {s.pointCode}
                  </td>
                  <td>{dateTime(s.startedAt)}</td>
                  <td>{dateTime(s.stoppedAt)}</td>
                  <td>{s.status === 'ACTIVE' ? <Elapsed since={s.startedAt} /> : duration(s.durationSeconds)}</td>
                  <td>{s.energyKwh === null ? '—' : `${s.energyKwh} kWh`}</td>
                  <td>
                    <Badge status={s.status} />
                  </td>
                  <td>
                    {s.status === 'ACTIVE' ? (
                      <button className="danger" disabled={action.busy} onClick={() => stop(s.id)}>
                        Şarjı durdur
                      </button>
                    ) : (
                      <Link to="/invoices">Fatura</Link>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
