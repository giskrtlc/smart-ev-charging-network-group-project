# Charging ve Billing

## charging-service (`chargingdb`)

| Metot ve yol | Açıklama |
|---|---|
| `POST /api/sessions` | Onaylı rezervasyondan oturum başlatır (201; zaten aktifse 200) |
| `POST /api/sessions/{id}/stop` | Durdurur; bitmiş oturumda tekrarı etkisizdir |
| `GET /api/sessions`, `GET /api/sessions/{id}` | Oturum geçmişi ve detayı |

- Başlatırken `reservation-service` çağrılır; kullanıcının token'ı iletildiği için sahiplik orada denetlenir.
- Aynı şarj noktasında tek aktif oturum olabilir (`POINT_BUSY`).
- Enerji = güç × 0.9 verim × simüle süre, en fazla 100 kWh. Varsayılan hızda 1 sn = 1 dk.

## Olay akışı

Exchange `ev.charging`. Oturum bitince `charging.session.completed` routing key'i ile `ChargingSessionCompleted`
yayınlanır (şema: [system-design.md](system-design.md)). Tüketiciler: billing (fatura), reservation
(`COMPLETED`), station (noktayı serbest bırakma).

**Transactional outbox:** Olay, oturumla aynı transaction'da veritabanına yazılır. `OutboxPublisher` broker onayı
(publisher confirm) alınca yayınlandı olarak işaretler. RabbitMQ kapalıysa sonraki turda tekrar dener. Teslimat
en az bir keredir.

## billing-service (`billingdb`)

| Metot ve yol | Açıklama |
|---|---|
| `GET /api/invoices`, `GET /api/invoices/{id}` | Fatura listesi ve detayı |
| `GET /api/invoices/session/{sessionId}` | Oturumun faturası |

Tutar = enerji (kWh) × rezervasyon anındaki kWh fiyatı, 2 haneye yuvarlanır. Ödeme simülasyonudur.

## Idempotency ve DLQ

- `invoices.session_id` üzerinde unique constraint vardır; önce kayıt aranır, yarış durumunda constraint tek
  faturayı garanti eder.
- İşlenemeyen mesaj 3 kez (1 sn, sonra 2 sn bekleyerek) denenir, ardından `ev.charging.dlx` üzerinden
  `billing.charging-session-completed.dlq` kuyruğuna gider. Okunamayan JSON doğrudan DLQ'ya gider.
- DLQ, RabbitMQ yönetim arayüzünden (`localhost:15672`) incelenir.

## Testler

`EnergyCalculatorTest`, `OutboxPublisherTest`, `ChargingApiTest`, `InvoiceServiceTest`, `InvoiceApiTest`,
`BillingMessagingTest` ve `ChargingToBillingFlowTest` (son ikisi Docker gerektirir).
