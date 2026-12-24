import { describe, expect, it } from 'vitest';
import { duration, toLocalInput } from './format.js';

describe('format', () => {
  it('formats durations', () => {
    expect(duration(null)).toBe('—');
    expect(duration(45)).toBe('45 sn');
    expect(duration(125)).toBe('2 dk 5 sn');
    expect(duration(3720)).toBe('1 sa 2 dk');
  });

  it('round-trips a datetime-local value', () => {
    const date = new Date(2026, 0, 2, 9, 5);
    expect(toLocalInput(date)).toBe('2026-01-02T09:05');
    expect(new Date(toLocalInput(date)).getTime()).toBe(date.getTime());
  });
});
