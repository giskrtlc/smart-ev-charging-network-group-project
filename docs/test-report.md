# Test Raporu

**Tarih:** 24 Aralık 2026. **Ortam:** Linux, JDK 21, Maven, Docker Engine 29 (Testcontainers için).

## Özet

| Kontrol | Sonuç |
|---|---|
| `mvn clean package` (backend testleri) | 58 test, 0 hata, 0 başarısız, 0 atlanan |
| Frontend `npm test` | 6 test geçti |
| Frontend `npm run build` | Başarılı |
| `docker compose config` | Geçerli |
| `scripts/e2e.sh` | Geçti (aşağıdaki ortam notuna bakın) |
| `docker compose build` + `up --wait` + `e2e.sh` | Geçti, tüm container'lar healthy (aşağıdaki ortam notuna bakın) |
| GitHub Actions iş akışı (`main`, commit `e2b849e`) | Geçti: backend testleri, frontend test ve build, Docker imajları, `compose up` ve `e2e.sh` |

**Ortam notu:** Tam stack, GitHub Actions'ın Ubuntu runner'ında proje dosyaları değiştirilmeden derlenip ayağa
kaldırıldı ve uçtan uca senaryodan geçti. macOS (arm64) üzerinde henüz çalıştırılmadı.

## Backend kapsamı

| Modül | Test sınıfı | Sayı | Ne doğruluyor |
|---|---|---|---|
| common-lib | `RemoteCallerTest` | 4 | Sınırlı retry, 4xx'te retry yok, timeout, kapalı servis |
| api-gateway | `ApiGatewayTest` | 4 | Yönlendirme, 503, `/internal` kapalı, CORS |
| auth | `AuthServiceTest` | 3 | BCrypt, tekrar kayıt, giriş hatası |
| auth | `AuthApiTest` | 6 | Kayıt ve giriş, 400, 401, 409, health ve OpenAPI erişimi |
| station | `StationServiceTest` | 4 | Filtreler, yarıçap, nokta serbest bırakma |
| station | `StationApiTest` | 6 | Örnek veri, filtre, 400, 404, ADMIN yetkisi, olaylar |
| reservation | `ReservationServiceTest` | 6 | Fiyat kopyası, çakışma, zaman aralığı, station kapalı |
| reservation | `ReservationApiTest` | 7 | Oluştur ve iptal, idempotency, 400, 401, 404, 409, 503 |
| reservation | `ReservationPostgresTest` | 1 | Gerçek PostgreSQL'de exclusion constraint |
| charging | `EnergyCalculatorTest` | 2 | Enerji hesabı ve sınırlar |
| charging | `OutboxPublisherTest` | 2 | Broker onayı ve broker kapalı |
| charging | `ChargingApiTest` | 5 | Başlat ve durdur, tek aktif oturum, hata aktarımı, yetki |
| billing | `InvoiceServiceTest` | 4 | Tutar, duplicate olay, eksik olay |
| billing | `InvoiceApiTest` | 2 | Fatura listesi, sahiplik, 401 |
| billing | `BillingMessagingTest` | 1 | Gerçek RabbitMQ'da idempotency ve DLQ |
| integration-tests | `ChargingToBillingFlowTest` | 1 | charging → RabbitMQ → billing |

API testleri H2 kullanır. PostgreSQL ve RabbitMQ gerektirenler Testcontainers ile çalışır; Docker kapalıysa
atlanırlar.

## Uçtan uca senaryo (`scripts/e2e.sh`)

Kayıt, 401 ve 400 kontrolleri, istasyon listeleme, rezervasyon (tekrar isteği 200, çakışma 409, başkasının kaydı 404,
iptal), şarj başlatma ve durdurma, noktanın `OCCUPIED` sonra `AVAILABLE` olması, fatura oluşumu ve yeniden gönderilen
olayın ikinci fatura üretmemesi. Tüm adımlar geçti.

## Sınırlamalar

- Kod kapsamı yüzdesi ölçülmedi.
- Frontend testleri yalnızca API istemcisi ve biçimlendirme yardımcılarını kapsar; bileşen ve tarayıcı testi yoktur.
- Yük, performans ve güvenlik testi yapılmadı.

## Yeniden çalıştırma

```bash
./mvnw test
cd frontend && npm ci && npm test && npm run build && cd ..
docker compose up --build -d --wait && ./scripts/e2e.sh
```
