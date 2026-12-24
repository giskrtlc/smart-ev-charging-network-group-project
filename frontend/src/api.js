const BASE_URL = import.meta.env.VITE_API_URL ?? '';
const TOKEN_KEY = 'smartev.token';

export class ApiError extends Error {
  constructor(status, problem) {
    const fields = problem?.errors ? Object.entries(problem.errors).map(([k, v]) => `${k}: ${v}`) : [];
    super([problem?.detail ?? `İstek başarısız (${status})`, ...fields].join(' — '));
    this.status = status;
    this.code = problem?.code;
  }
}

export const tokenStore = {
  get: () => globalThis.localStorage?.getItem(TOKEN_KEY) ?? null,
  set: (token) => globalThis.localStorage?.setItem(TOKEN_KEY, token),
  clear: () => globalThis.localStorage?.removeItem(TOKEN_KEY),
};

let onUnauthorized = () => {};
export const setUnauthorizedHandler = (handler) => {
  onUnauthorized = handler;
};

export async function request(path, { method = 'GET', body, params } = {}) {
  const query = new URLSearchParams(
    Object.entries(params ?? {}).filter(([, v]) => v !== '' && v !== undefined && v !== null && v !== false),
  ).toString();
  const token = tokenStore.get();
  let response;
  try {
    response = await fetch(`${BASE_URL}${path}${query ? `?${query}` : ''}`, {
      method,
      headers: {
        ...(body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
    });
  } catch {
    throw new ApiError(0, { detail: 'Sunucuya ulaşılamıyor.' });
  }
  const text = await response.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    data = null;
  }
  if (!response.ok) {
    if (response.status === 401 && token) onUnauthorized();
    throw new ApiError(response.status, data);
  }
  return data;
}

export const api = {
  register: (body) => request('/api/auth/register', { method: 'POST', body }),
  login: (body) => request('/api/auth/login', { method: 'POST', body }),
  me: () => request('/api/auth/me'),
  stations: (params) => request('/api/stations', { params }),
  station: (id) => request(`/api/stations/${id}`),
  busySlots: (pointId) => request(`/api/reservations/points/${pointId}/busy`),
  reservations: () => request('/api/reservations'),
  createReservation: (body) => request('/api/reservations', { method: 'POST', body }),
  confirmReservation: (id) => request(`/api/reservations/${id}/confirm`, { method: 'POST' }),
  cancelReservation: (id) => request(`/api/reservations/${id}/cancel`, { method: 'POST' }),
  sessions: () => request('/api/sessions'),
  startSession: (reservationId) => request('/api/sessions', { method: 'POST', body: { reservationId } }),
  stopSession: (id) => request(`/api/sessions/${id}/stop`, { method: 'POST' }),
  invoices: () => request('/api/invoices'),
};
