import { useNavigate } from 'react-router-dom';
import { api } from '../api.js';
import { Alert, Badge, Loading } from '../components.jsx';
import { dateTime, money } from '../format.js';
import { useAction, useLoad } from '../hooks.js';

export default function ReservationsPage() {
  const navigate = useNavigate();
  const { data, error, loading, reload } = useLoad(() => api.reservations(), [], 5000);
  const action = useAction();

  const act = (fn) =>
    action.run(async () => {
      await fn();
      await reload();
    });

  const start = (id) =>
    action.run(async () => {
      await api.startSession(id);
      navigate('/sessions');
    });

  return (
    <>
      <h1>Rezervasyonlarım</h1>
      <Alert error={action.error ?? error} />
      <Loading loading={loading} />
      {data?.length === 0 && <p className="muted">Henüz rezervasyonunuz yok.</p>}
      {data?.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>İstasyon</th>
                <th>Zaman</th>
                <th>Fiyat / kWh</th>
                <th>Durum</th>
                <th>İşlemler</th>
              </tr>
            </thead>
            <tbody>
              {data.map((r) => (
                <tr key={r.id}>
                  <td>
                    {r.stationName} · {r.pointCode}
                  </td>
                  <td>
                    {dateTime(r.startTime)} – {dateTime(r.endTime)}
                  </td>
                  <td>{money(r.pricePerKwh, r.currency)}</td>
                  <td>
                    <Badge status={r.status} />
                  </td>
                  <td className="actions">
                    {r.status === 'PENDING' && (
                      <button disabled={action.busy} onClick={() => act(() => api.confirmReservation(r.id))}>
                        Onayla
                      </button>
                    )}
                    {r.status === 'CONFIRMED' && (
                      <button disabled={action.busy} onClick={() => start(r.id)}>
                        {r.chargingStartedAt ? 'Oturuma git' : 'Şarjı başlat'}
                      </button>
                    )}
                    {(r.status === 'PENDING' || r.status === 'CONFIRMED') && !r.chargingStartedAt && (
                      <button
                        className="danger"
                        disabled={action.busy}
                        onClick={() => act(() => api.cancelReservation(r.id))}
                      >
                        İptal et
                      </button>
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
