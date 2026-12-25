/*
 * Aktif oturumun ekrandaki canlı tahmini. Değerler charging-service'in varsayılanlarıyla aynıdır
 * (SIMULATION_SPEED=60, verim 0.9, en fazla 100 kWh). Kesin değeri her zaman sunucu hesaplar.
 */
export const SIMULATION = { speed: 60, efficiency: 0.9, maxEnergyKwh: 100 };

export function liveEstimate(session, now = Date.now()) {
  const realSeconds = Math.max(0, (now - new Date(session.startedAt).getTime()) / 1000);
  const simulatedSeconds = realSeconds * SIMULATION.speed;
  const energyKwh = Math.min(
    SIMULATION.maxEnergyKwh,
    (session.powerKw * SIMULATION.efficiency * simulatedSeconds) / 3600,
  );
  return {
    simulatedSeconds,
    energyKwh,
    cost: energyKwh * session.pricePerKwh,
    percent: (energyKwh / SIMULATION.maxEnergyKwh) * 100,
  };
}
