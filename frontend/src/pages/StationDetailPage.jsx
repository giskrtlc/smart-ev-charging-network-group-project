import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Alert, Badge, Loading } from '../components.jsx';
import { Cable, Car, Charger } from '../festive.jsx';
import { connectorLabel, dateTime, money, statusLabel, toLocalInput } from '../format.js';
import { useAction, useLoad } from '../hooks.js';

function ReservationForm({ point }) {
  const navigate = useNavigate();
  const [start, setStart] = useState(() => toLocalInput(new Date(Date.now() + 2 * 60000)));
  const [minutes, setMinutes] = useState(60);
  const [autoConfirm, setAutoConfirm] = useState(true);
  const busySlots = useLoad(() => api.busySlots(point.id), [point.id]);
  const { busy, error, run } = useAction();

  const submit = (e) => {
    e.preventDefault();
    run(async () => {
      const startTime = new Date(start);
      await api.createReservation({
        chargingPointId: point.id,
        startTime: startTime.toISOString(),
        endTime: new Date(startTime.getTime() + minutes * 60000).toISOString(),
        autoConfirm,
      });
      navigate('/reservations');
    });
  };

  return (
    <form className="card" onSubmit={submit}>
      <h2>
        {point.code} için rezervasyon
      </h2>
      <div className="filters">
        <label>
          Başlangıç
          <input type="datetime-local" value={start} onChange={(e) => setStart(e.target.value)} required />
        </label>
        <label>
          Süre
          <select value={minutes} onChange={(e) => setMinutes(Number(e.target.value))}>
            {[30, 60, 120, 240].map((m) => (
              <option key={m} value={m}>
                {m} dakika
              </option>
            ))}
          </select>
        </label>
        <label className="check">
          <input type="checkbox" checked={autoConfirm} onChange={(e) => setAutoConfirm(e.target.checked)} />
          Hemen onayla
        </label>
        <button disabled={busy}>Rezerve et</button>
      </div>
      <Alert error={error} />
      {busySlots.data?.length > 0 && (
        <p className="muted">
          Dolu aralıklar (48 saat):{' '}
          {busySlots.data.map((s) => `${dateTime(s.startTime)} – ${dateTime(s.endTime)}`).join('; ')}
        </p>
      )}
    </form>
  );
}

/** İstasyonun canlı görünümü: her nokta bir park yeri olarak çizilir. */
function LiveStation({ points, mine, selected, onSelect }) {
  const inUse = points.filter((p) => mine.has(p.id) || p.status === 'OCCUPIED');
  const sum = (list) => list.reduce((total, p) => total + p.powerKw, 0);

  return (
    <div className="lot">
      <div className="lot-head">
        <span>
          <span className="dot" /> CANLI İSTASYON
        </span>
        <span>
          Kullanımdaki güç: <strong>{sum(inUse)}</strong> / {sum(points)} kW
        </span>
        <meter min="0" max={sum(points)} value={sum(inUse)} aria-label="Kullanımdaki güç" />
      </div>
      {points.map((p) => {
        const charging = mine.has(p.id);
        const state = charging ? 'ACTIVE' : p.status;
        const parked = charging || p.status === 'OCCUPIED';
        return (
          <button
            key={p.id}
            type="button"
            className={`bay ${state} ${selected === p.id ? 'selected' : ''}`}
            disabled={!onSelect || p.status === 'OUT_OF_SERVICE'}
            onClick={() => onSelect(p.id)}
          >
            <span className="bay-title">
              {p.code} · {connectorLabel[p.connectorType]} · {p.powerKw} kW
            </span>
            <span className="bay-scene">
              <Charger state={state} />
              <Cable active={parked} />
              {parked ? (
                <Car santa={charging} width={104} color={charging ? '#c8102e' : '#1c8a4a'} />
              ) : (
                <span className="empty-spot">{p.status === 'OUT_OF_SERVICE' ? '🚧' : 'P'}</span>
              )}
            </span>
            <span>{charging ? 'Aracın şarj oluyor' : statusLabel[p.status]}</span>
          </button>
        );
      })}
    </div>
  );
}

export default function StationDetailPage() {
  const { id } = useParams();
  const { user } = useAuth();
  const [selected, setSelected] = useState(null);
  const { data: station, error, loading } = useLoad(() => api.station(id), [id], 5000);
  // Kullanıcının süren oturumları park yerinde canlı olarak gösterilir.
  const sessions = useLoad(() => (user ? api.sessions() : Promise.resolve([])), [user], 5000);

  if (!station) {
    return (
      <>
        <Loading loading={loading} />
        <Alert error={error} />
      </>
    );
  }
  const point = station.points.find((p) => p.id === selected);
  const mine = new Set((sessions.data ?? []).filter((s) => s.status === 'ACTIVE').map((s) => s.chargingPointId));

  return (
    <>
      <p>
        <Link to="/">← İstasyonlar</Link>
      </p>
      <h1>{station.name}</h1>
      <p className="muted">
        {station.address}, {station.city} · {station.latitude.toFixed(4)}, {station.longitude.toFixed(4)}
      </p>
      <Alert error={error} />
      <LiveStation points={station.points} mine={mine} selected={selected} onSelect={user ? setSelected : null} />
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Nokta</th>
              <th>Soket</th>
              <th>Güç</th>
              <th>Fiyat / kWh</th>
              <th>Durum</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {station.points.map((p) => (
              <tr key={p.id}>
                <td>{p.code}</td>
                <td>{connectorLabel[p.connectorType]}</td>
                <td>{p.powerKw} kW</td>
                <td>{money(p.pricePerKwh, p.currency)}</td>
                <td>
                  <Badge status={p.status} />
                </td>
                <td>
                  {user && p.status !== 'OUT_OF_SERVICE' && (
                    <button onClick={() => setSelected(p.id)}>Seç</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {!user && (
        <p>
          Rezervasyon için <Link to="/login" state={{ from: `/stations/${id}` }}>giriş yapın</Link>.
        </p>
      )}
      {user && point && <ReservationForm key={point.id} point={point} />}
    </>
  );
}
