# ⚡ Smart EV Charging Network

Elektrikli araç şarj ağı için Java 21 / Spring Boot 3 mikroservis monoreposu: istasyon arama, rezervasyon,
simüle edilmiş şarj oturumu ve olay tabanlı faturalama. Tek komutla localde çalışır.

## Hızlı başlangıç

Gereksinim: Docker Desktop (Compose v2). Docker'a en az **4 GB** bellek ayırın.

```bash
docker compose up --build
```

İlk derleme birkaç dakika sürer. Tüm container'lar `healthy` olduğunda:

| Adres | Ne |
|---|---|
| http://localhost:3000 | Web arayüzü |
| http://localhost:8080/swagger-ui.html | Tüm servislerin Swagger UI'ı (sağ üstten servis seçilir) |
| http://localhost:8080/actuator/health | Gateway sağlık durumu |
| http://localhost:15672 | RabbitMQ yönetim arayüzü (`smartev` / `local-rabbit-password`) |

**Deneme akışı:** Kayıt ol → bir istasyon seç → şarj noktası seç → *Rezerve et* → *Şarjı başlat* → birkaç saniye
bekle → *Şarjı durdur* → *Faturalar*.

Simülasyon hızlandırılmıştır: varsayılan ayarda 1 gerçek saniye = 1 dakikalık şarj.

Durdurmak için `docker compose down`; verileri de silmek için `docker compose down -v`.

> **Güvenlik notu:** `.env` dosyası yokken compose yalnızca local geliştirme için varsayılan parola ve JWT anahtarı
> kullanır; portlar `127.0.0.1`'e bağlıdır. Başka bir ortamda çalıştırmadan önce `cp .env.example .env` ile tüm
> değerleri değiştirin. `.env` Git'e eklenmez.

## Mimari

```mermaid
flowchart LR
    UI[React / nginx :3000] --> GW[API Gateway :8080]
    GW --> AUTH[auth-service]
    GW --> ST[station-service]
    GW --> RES[reservation-service]
    GW --> CH[charging-service]
    GW --> BIL[billing-service]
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

Her veritabanı ayrı bir PostgreSQL container'ıdır ve yalnızca sahibi olan servisin erişebildiği ayrı bir Docker
ağındadır. Ayrıntılar (olay akışı, DLQ, güvenilirlik kararları): [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Proje yapısı

```
├── common-lib/           Ortak: hata formatı, JWT doğrulama, timeout/retry, olay sözleşmeleri
├── api-gateway/          Spring Cloud Gateway: routing, CORS, toplu Swagger
├── auth-service/         Kayıt, giriş, BCrypt, JWT
├── station-service/      İstasyon ve şarj noktaları, filtreleme, örnek veri
├── reservation-service/  Rezervasyon (çakışma engeli)
├── charging-service/     Şarj oturumu, outbox, olay yayını
├── billing-service/      Faturalama (idempotent tüketici)
├── integration-tests/    charging → RabbitMQ → billing akış testi
├── frontend/             React + Vite
├── scripts/e2e.sh        Uçtan uca senaryo
├── docker-compose.yml
└── .github/workflows/ci.yml
```

## API

Tüm istekler gateway üzerinden (`http://localhost:8080`) yapılır. 🔒 = `Authorization: Bearer <token>` gerekir.

| Metot | Yol | Açıklama |
|---|---|---|
| POST | `/api/auth/register` | `{email, password (8-72), fullName}` → token |
| POST | `/api/auth/login` | `{email, password}` → token |
| GET 🔒 | `/api/auth/me` | Profil |
| GET | `/api/stations` | Filtreler: `city`, `connectorType` (`TYPE2`, `CCS`, `CHADEMO`), `availableOnly`, `minPowerKw`, `lat`+`lng`+`radiusKm` |
| GET | `/api/stations/{id}` | İstasyon detayı |
| GET | `/api/stations/points/{pointId}` | Şarj noktası detayı |
| POST 🔒 ADMIN | `/api/stations` | İstasyon ekle |
| PATCH 🔒 ADMIN | `/api/stations/points/{pointId}/status` | `AVAILABLE`, `OCCUPIED`, `OUT_OF_SERVICE` |
| POST 🔒 | `/api/reservations` | `{chargingPointId, startTime, endTime, autoConfirm?}` (15 dk – 4 saat, en fazla 30 gün sonrası) |
| GET 🔒 | `/api/reservations`, `/api/reservations/{id}` | Kendi rezervasyonlarım |
| POST 🔒 | `/api/reservations/{id}/confirm` · `/cancel` | Onayla / iptal et |
| GET 🔒 | `/api/reservations/points/{pointId}/busy` | Dolu zaman aralıkları |
| POST 🔒 | `/api/sessions` | `{reservationId}` → şarj başlat |
| POST 🔒 | `/api/sessions/{id}/stop` | Şarj durdur |
| GET 🔒 | `/api/sessions`, `/api/sessions/{id}` | Oturum geçmişi |
| GET 🔒 | `/api/invoices`, `/api/invoices/{id}`, `/api/invoices/session/{sessionId}` | Faturalar |

**Rezervasyon durumları:** `PENDING` (yalnızca `autoConfirm: false` ise; zaman aralığını tutar) → `CONFIRMED` →
`COMPLETED` (şarj bitince) veya `CANCELLED`. Şarj başlatılmış rezervasyon iptal edilemez. Şarj, başlangıçtan en erken
15 dakika önce başlatılabilir.

### Hata formatı (RFC 7807)

```json
{
  "type": "urn:smart-ev:problem:slot-taken",
  "title": "Conflict",
  "status": 409,
  "detail": "Bu şarj noktası seçilen zaman aralığında dolu.",
  "instance": "/api/reservations",
  "code": "SLOT_TAKEN",
  "timestamp": "2026-01-01T10:00:00Z"
}
```

Doğrulama hataları (400) ayrıca alan bazlı bir `errors` nesnesi içerir. Kapalı bir servis 503, yanıt vermeyen 504 döner.

## Konfigürasyon

`.env.example` dosyasındaki değişkenler compose tarafından okunur.

| Değişken | Açıklama |
|---|---|
| `JWT_SECRET` | HS256 imza anahtarı, en az 32 karakter |
| `JWT_ISSUER`, `JWT_TTL` | Token yayıncısı ve ömrü (`PT2H`) |
| `*_DB_PASSWORD` | Servis başına veritabanı parolası (volume ilk oluşurken uygulanır) |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | Broker kimlik bilgileri |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | İkisi de verilirse açılışta admin hesabı oluşturulur |
| `CORS_ALLOWED_ORIGINS` | Gateway'e doğrudan erişebilecek tarayıcı origin'leri |
| `SIMULATION_SPEED` | Şarj simülasyonu hız çarpanı |
| `SEED_DATA` | Boş veritabanına örnek istasyon ekle |
| `FRONTEND_PORT`, `GATEWAY_PORT`, `RABBITMQ_UI_PORT` | Host portları |

Servisler ayrıca `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `RABBITMQ_HOST`, `*_SERVICE_URL`, `HTTP_CONNECT_TIMEOUT`,
`HTTP_READ_TIMEOUT`, `HTTP_MAX_ATTEMPTS` değişkenlerini okur.

## Testler

```bash
./mvnw test                                   # tüm backend testleri (JDK 21+)
cd frontend && npm ci && npm test             # frontend testleri
docker compose up --build -d --wait && ./scripts/e2e.sh   # uçtan uca (curl ve jq gerekir)
```

Maven kurmanız gerekmez (`mvnw`). Testcontainers kullanan testler Docker ister; Docker kapalıyken **atlanır**, bu
yüzden tam doğrulama için Docker açık olmalıdır.

| Tür | Nerede |
|---|---|
| Unit (JUnit 5 + Mockito) | `*ServiceTest`, `EnergyCalculatorTest`, `OutboxPublisherTest`, `RemoteCallerTest` |
| REST + repository (H2): 200/201, 400, 401/403, 404, 409, 503 | `*ApiTest` |
| Gateway: routing, CORS, kapalı servis | `ApiGatewayTest` |
| PostgreSQL çakışma kısıtı (Testcontainers) | `ReservationPostgresTest` |
| Idempotency + DLQ (gerçek RabbitMQ) | `BillingMessagingTest` |
| charging → RabbitMQ → billing | `ChargingToBillingFlowTest` |
| Uçtan uca | `scripts/e2e.sh` |

## CI/CD

`.github/workflows/ci.yml` her push ve pull request'te: Maven `verify`, frontend test + build, Docker imajlarının
derlenmesi, stack'in ayağa kaldırılıp `e2e.sh` çalıştırılması. İmajlar bir registry'ye gönderilmez ve deploy adımı
yoktur.

### GitHub'a gönderme

```bash
git add .
git commit -m "Smart EV Charging Network"
git remote add origin <repo-url>
git push -u origin main
```

## Sorun giderme

| Belirti | Çözüm |
|---|---|
| Parola değiştirdim, servis DB'ye bağlanamıyor | `docker compose down -v` (local veriler silinir) |
| Port kullanımda | `.env` içinde `FRONTEND_PORT` / `GATEWAY_PORT` / `RABBITMQ_UI_PORT` |
| Container'lar bellek yüzünden kapanıyor | Docker Desktop belleğini artırın |
| Bir servisin logu | `docker compose logs -f charging-service` |

## Bilinen sınırlamalar

Demo kapsamı dışında bırakılanlar:

- Ödeme simülasyonudur; her fatura doğrudan `PAID` olur.
- Süresi geçen `PENDING` / `CONFIRMED` rezervasyonlar otomatik kapatılmaz; rezervasyon süresi dolunca şarj otomatik durmaz.
- Giriş denemesi sınırlama (rate limiting), refresh token ve token iptali yoktur.
- JWT tarayıcıda `localStorage`'da tutulur; HS256 anahtarı servisler arasında paylaşılır (üretimde asimetrik imza önerilir).
- TLS yoktur.
