# Sistem Tasarımı

Smart EV Charging Network'ün servis sınırları, veri sahipliği, API'leri, olay sözleşmesi ve güvenilirlik kararları.
Kurulum için [README](../README.md), ek mimari notlar için [ARCHITECTURE.md](ARCHITECTURE.md).

## 1. Mimari diyagram

```mermaid
flowchart LR
    UI[React / nginx :3000] --> GW[API Gateway :8080]
    GW --> AUTH[auth-service :8081]
    GW --> ST[station-service :8082]
    GW --> RES[reservation-service :8083]
    GW --> CH[charging-service :8084]
    GW --> BIL[billing-service :8085]
    RES -- REST --> ST
    CH -- REST --> RES
    CH -- olaylar --> MQ[(RabbitMQ)]
    MQ --> BIL
    MQ --> RES
    MQ --> ST
    AUTH --- A[(authdb)]
    ST --- S[(stationdb)]
    RES --- R[(reservationdb)]
    CH --- C[(chargingdb)]
    BIL --- B[(billingdb)]
```

Tarayıcı yalnızca frontend ve gateway ile konuşur. 8081-8085 portları Docker ağı içinde kalır.

## 2. Servis sınırları ve veritabanı sahipliği

| Servis | Sorumluluk | Veritabanı ve tablolar | REST ile çağırdığı | Yayınladığı olay | Tükettiği olay |
|---|---|---|---|---|---|
| auth | Kayıt, giriş, JWT üretimi | `authdb`: `users` | – | – | – |
| station | İstasyon, şarj noktası, anlık müsaitlik | `stationdb`: `stations`, `charging_points` | – | – | started, completed |
| reservation | Rezervasyon yaşam döngüsü | `reservationdb`: `reservations` | station | – | completed |
| charging | Simüle şarj oturumu | `chargingdb`: `charging_sessions`, `outbox_events` | reservation | started, completed | – |
| billing | Fatura ve simüle ödeme | `billingdb`: `invoices` | – | – | completed |
| api-gateway | Yönlendirme, CORS, toplu Swagger | yok | – | – | – |

- Her veritabanı ayrı bir PostgreSQL container'ı, kullanıcısı ve yalnızca sahibinin bağlandığı bir Docker ağıdır.
  Hiçbir servis başka bir servisin veritabanına bağlanmaz.
- Şemalar Flyway ile yönetilir, Hibernate yalnızca doğrular (`ddl-auto: validate`).
- Rezervasyon istasyon adı, güç ve kWh fiyatını **kopyalar**. Sonraki fiyat değişikliği mevcut rezervasyonu etkilemez.

## 3. REST endpoint listesi

Dışarıdan erişim gateway üzerindendir. **Auth** sütunu: `–` herkese açık, `JWT` giriş gerekir, `ADMIN` yönetici.

| Servis | Metot ve yol | Auth | Açıklama |
|---|---|---|---|
| auth | `POST /api/auth/register` | – | Kayıt, 201 ve token |
| auth | `POST /api/auth/login` | – | Giriş, token |
| auth | `GET /api/auth/me` | JWT | Profil |
| station | `GET /api/stations` | – | `city`, `connectorType`, `availableOnly`, `minPowerKw`, `lat`, `lng`, `radiusKm` |
| station | `GET /api/stations/{id}` | – | İstasyon detayı |
| station | `GET /api/stations/points/{pointId}` | – | Şarj noktası detayı |
| station | `POST /api/stations` | ADMIN | İstasyon ekle |
| station | `PATCH /api/stations/points/{pointId}/status` | ADMIN | Nokta durumunu değiştir |
| reservation | `POST /api/reservations` | JWT | Oluştur (201, aynı istek tekrarında 200) |
| reservation | `GET /api/reservations` | JWT | Kendi rezervasyonlarım |
| reservation | `GET /api/reservations/{id}` | JWT | Detay |
| reservation | `POST /api/reservations/{id}/confirm` | JWT | Onayla |
| reservation | `POST /api/reservations/{id}/cancel` | JWT | İptal et |
| reservation | `GET /api/reservations/points/{pointId}/busy` | JWT | Dolu aralıklar (`from`, `to`) |
| charging | `POST /api/sessions` | JWT | Şarj başlat (201, zaten aktifse 200) |
| charging | `POST /api/sessions/{id}/stop` | JWT | Şarj durdur |
| charging | `GET /api/sessions` | JWT | Oturum geçmişi |
| charging | `GET /api/sessions/{id}` | JWT | Detay |
| billing | `GET /api/invoices` | JWT | Faturalarım |
| billing | `GET /api/invoices/{id}` | JWT | Fatura detayı |
| billing | `GET /api/invoices/session/{sessionId}` | JWT | Oturumun faturası |

Yalnızca servis ağı içinden (gateway yönlendirmez, yine JWT ister):

| Metot ve yol | Kullanan | Açıklama |
|---|---|---|
| `GET /internal/reservations/{id}` | charging | Kullanıcının rezervasyonu |
| `POST /internal/reservations/{id}/charging-claim` | charging | Rezervasyonu şarj için sahiplen |

Her serviste `GET /actuator/health`, `/v3/api-docs` ve `/swagger-ui.html` bulunur. Gateway'deki toplu arayüz
`/swagger-ui.html`, ham dokümanlar `/docs/{auth|station|reservation|charging|billing}` adresindedir.

## 4. Olaylar

| Öğe | Değer |
|---|---|
| Exchange | `ev.charging` (topic, durable) |
| Routing key | `charging.session.started`, `charging.session.completed` |
| Kuyruklar | `billing.charging-session-completed`, `reservation.charging-session-completed`, `station.charging-session-events` |
| Dead-letter exchange | `ev.charging.dlx` (direct) |
| DLQ | `<kuyruk adı>.dlq` |
| AMQP özellikleri | `contentType=application/json`, `type=<routing key>`, `messageId=outbox-<id>`, persistent |

### `ChargingSessionCompleted` şeması

| Alan | Tip | Açıklama |
|---|---|---|
| `sessionId` | UUID | Faturanın idempotency anahtarı |
| `reservationId` | UUID | Tamamlanacak rezervasyon |
| `userId` | UUID | Faturanın sahibi |
| `chargingPointId` | integer (int64) | Boşa çıkacak nokta |
| `stationName` | string | Faturada gösterilir |
| `startedAt`, `stoppedAt` | ISO-8601 zaman (UTC) | Oturum aralığı |
| `durationSeconds` | integer | Simüle edilen süre |
| `energyKwh` | decimal (3 hane) | Tüketilen enerji |
| `pricePerKwh` | decimal (2 hane) | Rezervasyon anındaki fiyat |
| `currency` | string (3) | Örn. `TRY` |

```json
{
  "sessionId": "7f9c2f0e-3b1a-4c55-9d7e-0a4f5b6c7d8e",
  "reservationId": "c823e9e4-2069-430d-92f3-92a36024b71f",
  "userId": "1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
  "chargingPointId": 9,
  "stationName": "Çankaya Meydan İstasyonu",
  "startedAt": "2026-01-01T10:00:00.000Z",
  "stoppedAt": "2026-01-01T10:00:03.000Z",
  "durationSeconds": 180,
  "energyKwh": 2.250,
  "pricePerKwh": 9.50,
  "currency": "TRY"
}
```

Fatura tutarı `energyKwh × pricePerKwh`, 2 haneye yarım yukarı yuvarlanır.

`ChargingSessionStarted` alanları: `sessionId`, `reservationId`, `userId`, `chargingPointId`, `startedAt`.

## 5. Hata yönetimi

Tüm servisler ve gateway RFC 7807 `application/problem+json` döner: `type`, `title`, `status`, `detail`, `instance`,
`code`, `timestamp`. Doğrulama hatalarında ayrıca alan bazlı `errors` bulunur.

| Durum | HTTP |
|---|---|
| Geçersiz alan veya gövde | 400 |
| Eksik veya geçersiz token | 401 |
| Yetkisiz rol | 403 |
| Kayıt yok ya da başka kullanıcıya ait | 404 |
| Çakışma (`SLOT_TAKEN`, `POINT_BUSY`, eşzamanlı güncelleme) | 409 |
| Uzak servisten geçersiz veya kalıcı hata yanıtı | 502 |
| Uzak servis kapalı | 503 |
| Gateway zaman aşımı | 504 |

Uzak servisin 4xx yanıtı, durum kodu ve `code` alanı korunarak çağırana iletilir.

## 6. Timeout ve retry

| Nerede | Ayar |
|---|---|
| Servisler arası REST | connect 2 sn, read 3 sn, en fazla 3 deneme, denemeler arası 200 ms ve 400 ms |
| Gateway | connect 2 sn, yanıt 25 sn |
| Broker onayı (publisher confirm) | 5 sn, gelmezse sonraki turda yeniden |
| Tüketici | 3 deneme (1 sn, 2 sn), sonra requeue edilmeden DLQ'ya |

REST retry yalnızca I/O hatası, timeout ve 502/503/504 için yapılır. Sadece idempotent çağrılarda kullanılır.

**DLQ:** Otomatik tüketilmez. RabbitMQ arayüzünden mesaj incelenir ve `ev.charging` exchange'ine aynı routing key ve
`type` değeriyle yeniden yayınlanır. Tüketiciler idempotent olduğu için bu güvenlidir.

## 7. Idempotency ve eşzamanlılık

| Nokta | Mekanizma |
|---|---|
| Fatura | `invoices.session_id` unique kısıtı ve ön kontrol |
| Aynı rezervasyon isteği | Mevcut kayıt 200 ile döner |
| Çakışan rezervasyon | PostgreSQL exclusion constraint (`PENDING`, `CONFIRMED`) |
| Şarj başlatma | `charging_sessions.reservation_id` unique |
| Nokta başına tek aktif oturum | Kısmi unique index |
| Şarj durdurma | Tamamlanmış oturum aynen döner, olay tekrar yazılmaz |
| Eşzamanlı güncelleme | Optimistic locking (`@Version`), 409 |

**Transactional outbox:** `charging-service` olayı, durum değişikliğiyle aynı transaction'da `outbox_events`
tablosuna yazar. Yayıncı satırları sırayla gönderir ve broker onayından sonra işaretler. Teslimat en az bir kezdir.
Yönlendirilemeyen bir `completed` olayı yayınlanmış sayılmaz.

## 8. Güvenlik

- Parolalar BCrypt ile hash'lenir.
- JWT HS256: `sub` kullanıcı UUID'si, `roles` `USER` veya `ADMIN`. Her servis imzayı kendisi doğrular.
- Gizli değerler environment variable ile verilir (`.env.example`).

Bilinen sınırlamalar README'dedir.
