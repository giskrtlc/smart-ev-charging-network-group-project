import { api } from '../api.js';
import { Alert, Badge, Loading } from '../components.jsx';
import { dateTime, money } from '../format.js';
import { useLoad } from '../hooks.js';

export default function InvoicesPage() {
  // Invoices are created asynchronously after a session ends, so keep polling.
  const { data, error, loading } = useLoad(() => api.invoices(), [], 3000);

  return (
    <>
      <h1>Faturalarım</h1>
      <Alert error={error} />
      <Loading loading={loading} />
      {data?.length === 0 && <p className="muted">Henüz fatura yok.</p>}
      {data?.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Tarih</th>
                <th>İstasyon</th>
                <th>Enerji</th>
                <th>Birim fiyat</th>
                <th>Tutar</th>
                <th>Durum</th>
                <th>Oturum</th>
              </tr>
            </thead>
            <tbody>
              {data.map((i) => (
                <tr key={i.id}>
                  <td>{dateTime(i.createdAt)}</td>
                  <td>{i.stationName}</td>
                  <td>{i.energyKwh} kWh</td>
                  <td>{money(i.pricePerKwh, i.currency)}</td>
                  <td>
                    <strong>{money(i.amount, i.currency)}</strong>
                  </td>
                  <td>
                    <Badge status={i.status} />
                  </td>
                  <td title={i.sessionId}>{i.sessionId.slice(0, 8)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
