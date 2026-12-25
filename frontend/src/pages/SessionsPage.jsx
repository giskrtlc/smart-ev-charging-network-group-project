import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Alert, Badge, Loading } from '../components.jsx';
import { Cable, Car, Charger } from '../festive.jsx';
import { dateTime, duration, money } from '../format.js';
import { useAction, useLoad } from '../hooks.js';
import { liveEstimate, SIMULATION } from '../simulation.js';

/** Enerji–zaman grafiği: dolu çizgi şu ana kadarki, kesik çizgi 100 kWh sınırına kalan yol. */
function EnergyChart({ percent }) {
  const x = 8 + (percent / 100) * 304;
  const y = 92 - (percent / 100) * 80;
  return (
    <figure className="chart">
      <figcaption>Aktarılan enerji – zaman (tahmini)</figcaption>
      <svg viewBox="0 0 320 100" role="img" aria-label={`Sınırın yüzde ${Math.floor(percent)} kadarı aktarıldı`}>
        {[12, 52, 92].map((line) => (
          <path key={line} className="gridline" d={`M8 ${line}H312`} />
        ))}
        <path className="ahead" d={`M${x} ${y}L312 12`} />
        <path className="area" d={`M8 92L${x} ${y}V92z`} />
        <path className="done" d={`M8 92L${x} ${y}`} />
        <circle cx={x} cy={y} r="4" />
        <text x="10" y="9">
          {SIMULATION.maxEnergyKwh} kWh
        </text>
      </svg>
    </figure>
  );
}

/** Aktif oturumun canlı simülasyon paneli; saniyede bir güncellenir. */
function LiveSession({ session, busy, onStop }) {
  const [now, setNow] = useState(Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, []);
  const live = liveEstimate(session, now);

  return (
    <section className="live">
      <h2>
        <span className="dot" /> CANLI · {session.stationName} · {session.pointCode}
      </h2>
      <div className="live-scene">
        <Charger state="ACTIVE" height={110} />
        <Cable active />
        <Car santa width={210} />
      </div>
      <div
        className="battery"
        role="progressbar"
        aria-label="Simülasyon enerji sınırı"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={Math.round(live.percent)}
      >
        <div style={{ width: `${live.percent}%` }} />
        <span>%{Math.floor(live.percent)}</span>
      </div>
      <div className="stats">
        <div>
          <strong>{live.energyKwh.toFixed(2)} kWh</strong>
          <span>Aktarılan enerji (tahmini)</span>
        </div>
        <div>
          <strong>{session.powerKw} kW</strong>
          <span>Şarj gücü</span>
        </div>
        <div>
          <strong>{duration(live.simulatedSeconds)}</strong>
          <span>Süre (simüle)</span>
        </div>
        <div>
          <strong>{money(live.cost, session.currency)}</strong>
          <span>Tutar (tahmini)</span>
        </div>
      </div>
      <EnergyChart percent={live.percent} />
      <button className="danger" disabled={busy} onClick={onStop}>
        Şarjı durdur
      </button>
    </section>
  );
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
      {data
        ?.filter((s) => s.status === 'ACTIVE')
        .map((s) => (
          <LiveSession key={s.id} session={s} busy={action.busy} onStop={() => stop(s.id)} />
        ))}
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
                  <td>{s.status === 'ACTIVE' ? 'Sürüyor' : duration(s.durationSeconds)}</td>
                  <td>{s.energyKwh === null ? '—' : `${s.energyKwh} kWh`}</td>
                  <td>
                    <Badge status={s.status} />
                  </td>
                  <td>
                    {s.status !== 'ACTIVE' && <Link to="/invoices">Fatura</Link>}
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
