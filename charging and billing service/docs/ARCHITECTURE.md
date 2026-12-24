# Mimari notlar

## Servis sınırları

| Servis | Sahip olduğu veri | Senkron çağırdığı | Yayınladığı | Tükettiği |
|---|---|---|---|---|
| auth | kullanıcılar | – | – | – |
| station | istasyon, şarj noktası | – | – | started, completed |
| reservation | rezervasyon | station | – | completed |
| charging | oturum, outbox | reservation | started, completed | – |
| billing | fatura | – | – | completed |

Hiçbir servis başka bir servisin veritabanına bağlanmaz. Gerekli veriler REST ile alınır veya olayın içinde taşınır.
Rezervasyon anında istasyon adı, güç ve **kWh fiyatı kopyalanır**; sonradan yapılan fiyat değişikliği mevcut
rezervasyonu etkilemez.

## Uçtan uca akış

```mermaid
sequenceDiagram
    participant U as Kullanıcı
    participant R as reservation
    participant S as station
    participant C as charging
    participant Q as RabbitMQ
    participant B as billing
    U->>R: POST /api/reservations
    R->>S: GET point (timeout + retry)
    R-->>U: 201 CONFIRMED
    U->>C: POST /api/sessions
    C->>R: GET + charging-claim (kullanıcının token'ı ile)
    C->>C: oturum + outbox (tek transaction)
    C->>Q: charging.session.started
    Q->>S: nokta OCCUPIED
    U->>C: POST /api/sessions/{id}/stop
    C->>C: oturum COMPLETED + outbox
    C->>Q: charging.session.completed (ChargingSessionCompleted)
    Q->>B: fatura oluştur
    Q->>R: rezervasyon COMPLETED
    Q->>S: nokta AVAILABLE
```

Fatura asenkron oluştuğu için durdurma yanıtından kısa süre sonra görünür.

## RabbitMQ topolojisi

| Öğe | Değer |
|---|---|
| Exchange | `ev.charging` (topic, durable) |
| Kuyruklar | `billing.charging-session-completed`, `reservation.charging-session-completed`, `station.charging-session-events` |
| Dead-letter exchange | `ev.charging.dlx` (direct) |
| DLQ | `<kuyruk adı>.dlq` |

`ChargingSessionCompleted` örneği:

```json
{
  "sessionId": "…", "reservationId": "…", "userId": "…", "chargingPointId": 1,
  "stationName": "…", "startedAt": "…", "stoppedAt": "…", "durationSeconds": 180,
  "energyKwh": 2.250, "pricePerKwh": 9.50, "currency": "TRY"
}
```

AMQP `type` özelliği olayın routing key'ini taşır (dead-letter sonrası da korunur).

### Hata yönetimi ve DLQ

1. Tüketici hata alırsa mesaj 3 kez denenir (1 sn, 2 sn bekleme).
2. Hâlâ başarısızsa **requeue edilmeden** reddedilir ve ilgili `.dlq` kuyruğuna düşer. Böylece bozuk bir mesaj
   kuyruğu sonsuz döngüyle tıkamaz.
3. DLQ'lar otomatik tüketilmez. İnceleme ve yeniden gönderme: RabbitMQ UI → *Queues* → `.dlq` kuyruğu →
   *Get messages* ile içeriği kopyalayın → *Exchanges* → `ev.charging` → *Publish message*
   (routing key `charging.session.completed`, property `type` aynı değer). Tüketiciler idempotent olduğu için
   daha önce işlenmiş bir olayı yeniden göndermek güvenlidir.

## Güvenilirlik kararları

### Olay kaybı: transactional outbox
`charging-service` olayı broker'a doğrudan göndermez; durum değişikliğiyle **aynı transaction'da** `outbox_events`
tablosuna yazar. Zamanlanmış bir yayıncı satırları sırayla gönderir ve yalnızca broker onayı (publisher confirm)
gelince işaretler. RabbitMQ kapalıyken şarj durdurulabilir, olay broker dönünce gönderilir. Teslimat
*en az bir kez*dir.

`completed` olayı hiçbir kuyruğa yönlendirilemezse yayınlanmış sayılmaz. İlk açılışta kuyrukların hazır olması için
compose, `charging-service`'i tüketicilerden sonra başlatır; kuyruklar durable'dır.

### Idempotency
| Nokta | Mekanizma |
|---|---|
| Fatura | `invoices.session_id` unique kısıtı + ön kontrol |
| Aynı rezervasyon isteği | mevcut kayıt 200 ile döner |
| Şarj başlatma | `reservation_id` unique; aktif oturum tekrar döner |
| Şarj durdurma | tamamlanmış oturum değişmeden döner, olay tekrar yazılmaz |
| İptal / onay / claim | tekrarında etkisizdir |

### Eşzamanlılık
- Çakışan rezervasyon: PostgreSQL **exclusion constraint** (`[start, end)` aralıkları, `PENDING`/`CONFIRMED`).
- Şarj noktası başına tek aktif oturum: kısmi unique index.
- Aynı kaydın eşzamanlı güncellenmesi: optimistic locking (`@Version`) → 409.

H2 bu PostgreSQL'e özgü kısıtları desteklemediği için Flyway'in `{vendor}` klasörüyle yalnızca PostgreSQL'de
uygulanır; `ReservationPostgresTest` gerçek veritabanında doğrular.

### Senkron çağrılar
Connect timeout 2 sn, read timeout 3 sn, en fazla 3 deneme. Yalnızca geçici hatalar (I/O, timeout, 502/503/504)
tekrarlanır; 4xx yanıtları aynen iletilir. Retry yalnızca idempotent işlemlerde kullanılır. Gateway yanıt süresi
sınırı 25 sn'dir.

## Güvenlik

- Parolalar BCrypt ile saklanır; hatalı girişte e-postanın kayıtlı olup olmadığı belli edilmez.
- JWT (HS256): `sub` = kullanıcı UUID'si, `roles` = `USER` / `ADMIN`. Her servis imzayı kendisi doğrular.
- Başka kullanıcının kaydına erişim 404 döner.
- `/internal/**` uçları gateway'den yönlendirilmez ve yine JWT ister.
- Servis portları host'a açılmaz; yalnızca gateway, frontend ve RabbitMQ UI (`127.0.0.1`).
- Container'lar root olmayan kullanıcıyla çalışır (backend imajları).
