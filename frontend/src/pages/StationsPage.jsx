import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Alert, Loading } from '../components.jsx';
import { Charger, HeroScene } from '../festive.jsx';
import { connectorLabel, statusLabel } from '../format.js';
import { useLoad } from '../hooks.js';
import StationMap from '../StationMap.jsx';

const EMPTY = { city: '', connectorType: '', availableOnly: false, minPowerKw: '', lat: '', lng: '', radiusKm: '' };

export default function StationsPage() {
  const [filters, setFilters] = useState(EMPTY);
  const [locationError, setLocationError] = useState(null);
  const { data, error, loading } = useLoad(() => api.stations(filters), [filters]);
  const all = useLoad(() => api.stations(), []);
  const cities = [...new Set((all.data ?? []).map((s) => s.city))];
  const points = (all.data ?? []).flatMap((s) => s.points);
  const stats = [
    ['İstasyon', all.data?.length],
    ['Müsait nokta', all.data && `${points.filter((p) => p.status === 'AVAILABLE').length} / ${points.length}`],
    ['En yüksek güç', all.data && `${Math.max(0, ...points.map((p) => p.powerKw))} kW`],
  ];
  const set = (patch) => setFilters((f) => ({ ...f, ...patch }));

  const nearMe = () => {
    setLocationError(null);
    navigator.geolocation.getCurrentPosition(
      ({ coords }) =>
        set({ lat: coords.latitude.toFixed(5), lng: coords.longitude.toFixed(5), radiusKm: filters.radiusKm || '25' }),
      () => setLocationError(new Error('Konum alınamadı. Tarayıcı iznini kontrol edin.')),
    );
  };

  return (
    <>
      <HeroScene>
        <h1>Şarj istasyonları</h1>
        <p>Yılbaşı yolculuğunda kızağın da aracın da şarjsız kalmasın.</p>
        <div className="stats">
          {stats.map(([label, value]) => (
            <div key={label}>
              <strong>{value ?? '—'}</strong>
              <span>{label}</span>
            </div>
          ))}
        </div>
      </HeroScene>
      <div className="card filters">
        <label>
          Şehir
          <select value={filters.city} onChange={(e) => set({ city: e.target.value })}>
            <option value="">Tümü</option>
            {cities.map((c) => (
              <option key={c}>{c}</option>
            ))}
          </select>
        </label>
        <label>
          Soket tipi
          <select value={filters.connectorType} onChange={(e) => set({ connectorType: e.target.value })}>
            <option value="">Tümü</option>
            {Object.entries(connectorLabel).map(([value, label]) => (
              <option key={value} value={value}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <label>
          En az güç (kW)
          <input type="number" min="0" value={filters.minPowerKw} onChange={(e) => set({ minPowerKw: e.target.value })} />
        </label>
        <label className="check">
          <input
            type="checkbox"
            checked={filters.availableOnly}
            onChange={(e) => set({ availableOnly: e.target.checked })}
          />
          Yalnızca müsait
        </label>
        <button type="button" className="secondary" onClick={nearMe}>
          Yakınımdakiler
        </button>
        {filters.lat && (
          <label>
            Yarıçap (km)
            <input type="number" min="1" value={filters.radiusKm} onChange={(e) => set({ radiusKm: e.target.value })} />
          </label>
        )}
        <button type="button" className="link" onClick={() => setFilters(EMPTY)}>
          Temizle
        </button>
      </div>
      <Alert error={error ?? locationError} />
      <Loading loading={loading} />
      {data?.length === 0 && <p className="muted">Filtrelere uyan istasyon yok.</p>}
      <StationMap
        stations={data ?? []}
        userLocation={filters.lat ? [Number(filters.lat), Number(filters.lng)] : null}
      />
      <div className="grid">
        {data?.map((station) => (
          <Link key={station.id} to={`/stations/${station.id}`} className="card station">
            <h2>{station.name}</h2>
            <p className="muted">{station.address}</p>
            <p>
              {station.city}
              {station.distanceKm !== null && ` · ${station.distanceKm} km`}
            </p>
            <div className="mini-bays">
              {station.points.map((p) => (
                <span key={p.id} title={`${p.code} · ${statusLabel[p.status]}`}>
                  <Charger state={p.status} height={44} />
                  <small>{p.code}</small>
                </span>
              ))}
            </div>
            <p>
              <strong>{station.availablePoints}</strong> / {station.points.length} nokta müsait
            </p>
            <p className="muted">{[...new Set(station.points.map((p) => connectorLabel[p.connectorType]))].join(', ')}</p>
          </Link>
        ))}
      </div>
    </>
  );
}
