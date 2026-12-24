import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, request, setUnauthorizedHandler } from './api.js';

const respond = (status, body) =>
  vi.fn().mockResolvedValue(new Response(body ? JSON.stringify(body) : null, { status }));

describe('request', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('drops empty query parameters', async () => {
    const fetch = respond(200, []);
    vi.stubGlobal('fetch', fetch);
    await request('/api/stations', { params: { city: 'Ankara', connectorType: '', availableOnly: false } });
    expect(fetch.mock.calls[0][0]).toBe('/api/stations?city=Ankara');
  });

  it('turns problem responses into readable errors', async () => {
    vi.stubGlobal('fetch', respond(409, { detail: 'Dolu', code: 'SLOT_TAKEN' }));
    await expect(request('/api/reservations', { method: 'POST', body: {} })).rejects.toMatchObject({
      message: 'Dolu',
      status: 409,
      code: 'SLOT_TAKEN',
    });
  });

  it('includes field errors and reports network failures', async () => {
    expect(new ApiError(400, { detail: 'Geçersiz', errors: { email: 'zorunlu' } }).message).toBe(
      'Geçersiz — email: zorunlu',
    );
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('offline')));
    await expect(request('/api/stations')).rejects.toMatchObject({ status: 0 });
  });

  it('signs the user out when a stored token is rejected', async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    vi.stubGlobal('localStorage', { getItem: () => 'expired', setItem: () => {}, removeItem: () => {} });
    vi.stubGlobal('fetch', respond(401, { detail: 'x' }));
    await expect(request('/api/auth/me')).rejects.toThrow();
    expect(handler).toHaveBeenCalledOnce();
  });
});
