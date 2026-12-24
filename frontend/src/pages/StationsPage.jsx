import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Alert, Loading } from '../components.jsx';
import { connectorLabel } from '../format.js';
import { useLoad } from '../hooks.js';

const EMPTY = { city: '', connectorType: '', availableOnly: false, minPowerKw: '', lat: '', lng: '', radiusKm: '' };

export default function StationsPage() {
  const [filters, setFilters] = useState(EMPTY);
  const [locationError, setLocationError] = useState(null);
  const { data, error, loading } = useLoad(() => api.stations(filters), [filters]);
  const all = useLoad(() => api.stations(), []);
  const cities = [...new Set((all.data ?? []).map((s) => s.city))];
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
      <h1>Şarj istasyonları</h1>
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
      <div className="grid">
        {data?.map((station) => (
          <Link key={station.id} to={`/stations/${station.id}`} className="card station">
            <h2>{station.name}</h2>
            <p className="muted">{station.address}</p>
            <p>
              {station.city}
              {station.distanceKm !== null && ` · ${station.distanceKm} km`}
            </p>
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
