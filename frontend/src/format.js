export const dateTime = (iso) =>
  iso ? new Date(iso).toLocaleString('tr-TR', { dateStyle: 'short', timeStyle: 'short' }) : '—';

export const money = (amount, currency = 'TRY') =>
  new Intl.NumberFormat('tr-TR', { style: 'currency', currency }).format(amount);

export const duration = (seconds) => {
  if (seconds === null || seconds === undefined) return '—';
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  return [h && `${h} sa`, m && `${m} dk`, (!h && `${s} sn`) || ''].filter(Boolean).join(' ');
};

/** Value for <input type="datetime-local">, which expects local time without a zone. */
export const toLocalInput = (date) => {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 16);
};

export const connectorLabel = { TYPE2: 'Type 2', CCS: 'CCS', CHADEMO: 'CHAdeMO' };

export const statusLabel = {
  AVAILABLE: 'Müsait',
  OCCUPIED: 'Dolu',
  OUT_OF_SERVICE: 'Servis dışı',
  PENDING: 'Beklemede',
  CONFIRMED: 'Onaylı',
  CANCELLED: 'İptal',
  COMPLETED: 'Tamamlandı',
  ACTIVE: 'Şarj oluyor',
  PAID: 'Ödendi',
};
