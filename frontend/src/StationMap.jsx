import { useEffect, useRef } from 'react';
import { useNavigate } from 'react-router-dom';
import L from 'leaflet';
import 'leaflet/dist/leaflet.css';

const TILES = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png';
const TURKEY = [39, 33];

/** Müsait nokta varsa yeşil, yoksa kırmızı iğne; üzerinde müsait nokta sayısı yazar. */
const pin = (station) =>
  L.divIcon({
    className: '',
    html: `<span class="pin ${station.availablePoints > 0 ? '' : 'full'}"><b>${Number(station.availablePoints)}</b></span>`,
    iconSize: [34, 42],
    iconAnchor: [17, 40],
    popupAnchor: [0, -36],
  });

/** İstasyon adı sunucudan geldiği için açılır pencere metin olarak (HTML değil) kurulur. */
function popup(station, open) {
  const box = document.createElement('div');
  const name = document.createElement('strong');
  name.textContent = station.name;
  const info = document.createElement('p');
  info.textContent = `${station.city} · ${station.availablePoints} / ${station.points.length} nokta müsait`;
  const button = document.createElement('button');
  button.type = 'button';
  button.textContent = 'İstasyonu aç';
  button.addEventListener('click', open);
  box.append(name, info, button);
  return box;
}

export default function StationMap({ stations, userLocation }) {
  const element = useRef(null);
  const map = useRef(null);
  const layer = useRef(null);
  const view = useRef('');
  const navigate = useNavigate();

  useEffect(() => {
    map.current = L.map(element.current, { scrollWheelZoom: false }).setView(TURKEY, 6);
    // OpenStreetMap, Referer başlığı olmayan istekleri reddeder; nginx ise "no-referrer" gönderiyor.
    L.tileLayer(TILES, {
      maxZoom: 19,
      referrerPolicy: 'strict-origin-when-cross-origin',
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> katkıcıları',
    }).addTo(map.current);
    layer.current = L.layerGroup().addTo(map.current);
    return () => {
      map.current.remove();
      view.current = '';
    };
  }, []);

  useEffect(() => {
    layer.current.clearLayers();
    const places = stations.map((s) => [s.latitude, s.longitude]);
    stations.forEach((s) =>
      L.marker([s.latitude, s.longitude], { icon: pin(s), title: s.name, alt: s.name })
        .bindPopup(popup(s, () => navigate(`/stations/${s.id}`)))
        .addTo(layer.current),
    );
    if (userLocation) {
      places.push(userLocation);
      L.circleMarker(userLocation, { radius: 8, color: '#fff', fillColor: '#1d6fd6', fillOpacity: 1 })
        .bindTooltip('Buradasınız')
        .addTo(layer.current);
    }
    // Yalnızca gösterilen yerler değişince yeniden ortala; kullanıcının yakınlaştırması korunsun.
    const key = JSON.stringify(places);
    if (places.length && key !== view.current) {
      view.current = key;
      map.current.fitBounds(places, { padding: [40, 40], maxZoom: 14, animate: false });
    }
  }, [stations, userLocation?.[0], userLocation?.[1]]);

  return <div ref={element} className="map" role="region" aria-label="Şarj istasyonları haritası" />;
}
