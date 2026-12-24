# Reservation Service

Rezervasyon oluşturma, görüntüleme, onaylama ve iptal etme. Kendi veritabanı `reservationdb`'dir; istasyon verisine
yalnızca `station-service`'in REST API'si üzerinden erişir.

## Endpoint'ler (JWT gerekli)

| Metot ve yol | Açıklama |
|---|---|
| `POST /api/reservations` | Oluşturur (201). Aynı istek tekrarlanırsa mevcut kayıt döner (200) |
| `GET /api/reservations` | Kullanıcının rezervasyonları |
| `GET /api/reservations/{id}` | Detay. Başkasının kaydı 404 döner |
| `POST /api/reservations/{id}/confirm` | `PENDING` kaydı onaylar |
| `POST /api/reservations/{id}/cancel` | İptal eder. Şarj başlamışsa 409 |
| `GET /api/reservations/points/{pointId}/busy` | Noktanın dolu zaman aralıkları |
| `GET /internal/reservations/{id}` | `charging-service` için; gateway dışarı açmaz |
| `POST /internal/reservations/{id}/charging-claim` | Rezervasyonu şarj için ayırır; tekrarı etkisizdir |

## Kurallar

- Süre 15 dakika ile 4 saat arasıdır; en fazla 30 gün sonrası için yapılır.
- Varsayılan durum `CONFIRMED`; `autoConfirm=false` ise `PENDING`.
- Şarj en erken başlangıçtan 15 dakika önce başlatılabilir (`RESERVATION_EARLY_START`).
- kWh fiyatı ve güç rezervasyon anında kopyalanır; sonradan fiyat değişse de fatura bu fiyattan kesilir.

## station-service ile senkron iletişim

`StationClient`, `GET /api/stations/points/{id}` çağrısını `RestClient` ile yapar (`common-lib` içindeki
`RemoteCaller`).

- Bağlantı zaman aşımı 2 sn, okuma zaman aşımı 3 sn, en fazla 3 deneme (artan bekleme ile).
- Yalnızca I/O hatası, zaman aşımı ve 502/503/504 tekrar denenir. 4xx tekrar denenmez ve çağırana iletilir.
- Servise ulaşılamazsa 503 `SERVICE_UNAVAILABLE` döner.
- Uzak çağrı veritabanı transaction'ının dışında yapılır.

## Çakışma ve idempotency

1. Kayıttan önce aynı noktada çakışan `PENDING` / `CONFIRMED` rezervasyon aranır.
2. Eşzamanlı isteklerde PostgreSQL exclusion constraint (`ex_reservation_overlap`) ikinci kaydı reddeder; 409
   `SLOT_TAKEN` döner.

## Olaylar

`reservation.charging-session-completed` kuyruğunu dinler ve rezervasyonu `COMPLETED` yapar.

## Testler

`ReservationServiceTest`, `ReservationApiTest`, `ReservationPostgresTest` (Docker gerektirir).
