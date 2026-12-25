import { describe, expect, it } from 'vitest';
import { liveEstimate } from './simulation.js';

const session = { startedAt: '2026-01-01T10:00:00Z', powerKw: 100, pricePerKwh: 10 };
const at = (seconds) => Date.parse(session.startedAt) + seconds * 1000;

describe('liveEstimate', () => {
  it('counts one real second as one simulated minute', () => {
    const estimate = liveEstimate(session, at(10));
    expect(estimate.simulatedSeconds).toBe(600);
    expect(estimate.energyKwh).toBeCloseTo(15);
    expect(estimate.cost).toBeCloseTo(150);
  });

  it('stops at the simulation limit', () => {
    expect(liveEstimate(session, at(3600)).energyKwh).toBe(100);
    expect(liveEstimate(session, at(3600)).percent).toBe(100);
  });

  it('never goes negative when the browser clock is behind', () => {
    expect(liveEstimate(session, at(-5)).energyKwh).toBe(0);
  });
});
