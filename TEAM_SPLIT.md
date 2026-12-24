# Takım görev dağılımı ve GitHub yükleme planı

Tek repo: https://github.com/giskrtlc/smart-ev-charging-network (sahibi Sena, `giskrtlc`). Herkes **kendi bilgisayarından, kendi GitHub hesabıyla** yükler.

## 1. Kim ne yapıyor

| Sıra | Kişi | Sorumluluk |
|---|---|---|
| 1 | **Mehmet Türkan** (Öğrenci 1) | Ortak iskelet, Station Service, API Gateway, Docker Compose, README |
| 2 | **Sena** (Öğrenci 2) | Reservation, Auth, React arayüzü, tasarım dokümanı |
| 3 | **Alperen Aydın** (Öğrenci 3) | Charging, Billing, RabbitMQ olay akışı, E2E, CI, test raporu |

### Mehmet'in dosyaları

- `common-lib/`, `station-service/`, `api-gateway/`
- `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `.gitignore`, `.gitattributes`, `.dockerignore`, `.env.example`
- `docker-compose.yml`, `README.md`, `TEAM_SPLIT.md`, `docs/ARCHITECTURE.md`

### Sena'nın dosyaları

- `auth-service/`, `reservation-service/`, `frontend/`
- `docs/system-design.md`, `docs/reservation.md`
- Anlatacağı ortak kod: `common-lib/.../http/` (station'a senkron çağrı), `common-lib/.../security/` (JWT doğrulama)

### Alperen'in dosyaları

- `charging-service/`, `billing-service/`, `integration-tests/`
- `scripts/e2e.sh`, `.github/workflows/ci.yml`
- `docs/charging-billing.md`, `docs/test-report.md`
- Anlatacağı ortak kod: `common-lib/.../events/`, `common-lib/.../messaging/`

## 2. Hazırlık (ilk yüklemeden önce)

### 2.1 Sena: repo ve davet

1. https://github.com/new adresinde adı `smart-ev-charging-network` olan **boş** bir repo açın. README, .gitignore ve
   lisans **eklemeyin**.
2. https://github.com/giskrtlc/smart-ev-charging-network/settings/access adresinde *Add people* ile Mehmet ve Alperen'in GitHub kullanıcı adlarını ekleyin.

Mehmet ve Alperen davet e-postasından ya da https://github.com/giskrtlc/smart-ev-charging-network/invitations adresinden kabul eder.

### 2.2 Sena: dosyaları arkadaşlara gönderme

```bash
cd ~
zip -r ev-kaynak.zip smart-ev-charging-network -x '*/.git/*' '*/target/*' '*/node_modules/*' '*/dist/*' '*/.env'
```

`~/ev-kaynak.zip` dosyasını Drive veya WhatsApp ile gönderin. Mehmet ve Alperen zip'i **ev klasörüne** açar; sonuçta
`~/smart-ev-charging-network` klasörü oluşmalı (içinde doğrudan `pom.xml` olmalı).

### 2.3 Herkes: araçlar ve kimlik

Gerekli: Git, Java 21 (JDK). Son kontrol için Docker Desktop.

**Windows kullanan**, aşağıdaki tüm komutları PowerShell'de değil **Git Bash**'te çalıştırır (Git for Windows ile gelir).

Kimlik (her kişi kendi bilgisayarında, **yalnızca kendi** satırları). E-posta, GitHub hesabınızda kayıtlı olan
olmalı; yoksa commit'ler profilinize sayılmaz.

```bash
git config --global user.name "Mehmet Türkan"
git config --global user.email "MEHMETIN_GITHUB_EPOSTASI"
```

```bash
git config --global user.name "Sena"
git config --global user.email "SENANIN_GITHUB_EPOSTASI"
```

```bash
git config --global user.name "Alperen Aydın"
git config --global user.email "ALPERENIN_GITHUB_EPOSTASI"
```

GitHub'a giriş (push parola kabul etmez):

- **Mac:** `brew install gh` sonra `gh auth login` (GitHub.com, HTTPS, tarayıcıyla giriş).
- **Windows:** ilk `git push` sırasında tarayıcı açılır; kendi hesabınızla giriş yapın.

## 3. Yükleme (sırayla)

**Kural:** Sıradaki kişi, önceki PR `main`'e birleşmeden başlamaz. PR'larda yeşil butonun yanındaki oktan
**Create a merge commit** seçin; "Squash and merge" commit geçmişini siler. Proje 3. PR birleşince tamamlanır.

### 3.1 Mehmet (ilk)

```bash
SRC=~/smart-ev-charging-network
git clone https://github.com/giskrtlc/smart-ev-charging-network.git ~/ev-repo
cd ~/ev-repo
git checkout -B main
cp -R "$SRC/.mvn" "$SRC/mvnw" "$SRC/mvnw.cmd" "$SRC/.gitignore" "$SRC/.gitattributes" "$SRC/.dockerignore" "$SRC/.env.example" "$SRC/common-lib" .
grep -vE '<module>(api-gateway|auth-service|station-service|reservation-service|charging-service|billing-service|integration-tests)<' "$SRC/pom.xml" > pom.xml
git add .mvn mvnw mvnw.cmd .gitignore .gitattributes .dockerignore .env.example pom.xml common-lib
git update-index --chmod=+x mvnw
git commit -m "Set up Maven skeleton and common library"
git push -u origin main

git checkout -b feature/station-platform
cp -R "$SRC/station-service" "$SRC/api-gateway" .
grep -vE '<module>(auth-service|reservation-service|charging-service|billing-service|integration-tests)<' "$SRC/pom.xml" > pom.xml
git add pom.xml station-service/pom.xml station-service/Dockerfile station-service/src/main
git commit -m "Add station service with filtering and seed data"
git add station-service/src/test
git commit -m "Add station service tests"
git add api-gateway
git commit -m "Add API gateway with routing and CORS"
cp "$SRC/docker-compose.yml" "$SRC/README.md" "$SRC/TEAM_SPLIT.md" .
mkdir -p docs
cp "$SRC/docs/ARCHITECTURE.md" docs/
git add docker-compose.yml
git commit -m "Add Docker Compose environment"
git add README.md TEAM_SPLIT.md docs/ARCHITECTURE.md
git commit -m "Add README, team plan and architecture notes"
./mvnw -B verify
git push -u origin feature/station-platform
```

PR: https://github.com/giskrtlc/smart-ev-charging-network/compare/main...feature/station-platform?expand=1
*Create pull request*, Sena inceler, **Create a merge commit**.

### 3.2 Sena (Mehmet'in PR'ı birleşince)

```bash
SRC=~/smart-ev-charging-network
git clone https://github.com/giskrtlc/smart-ev-charging-network.git ~/ev-repo
cd ~/ev-repo
git checkout -b feature/reservation-auth-ui
cp -R "$SRC/auth-service" "$SRC/reservation-service" .
grep -vE '<module>(charging-service|billing-service|integration-tests)<' "$SRC/pom.xml" > pom.xml
git add pom.xml auth-service
git commit -m "Add auth service with BCrypt and JWT"
git add reservation-service/pom.xml reservation-service/Dockerfile reservation-service/src/main
git commit -m "Add reservation service with station validation and overlap protection"
git add reservation-service/src/test
git commit -m "Add reservation tests"
cp -R "$SRC/frontend" .
git add frontend
git commit -m "Add React frontend"
mkdir -p docs
cp "$SRC/docs/system-design.md" "$SRC/docs/reservation.md" docs/
git add docs/system-design.md docs/reservation.md
git commit -m "Add system design and reservation documentation"
./mvnw -B verify
git push -u origin feature/reservation-auth-ui
```

PR: https://github.com/giskrtlc/smart-ev-charging-network/compare/main...feature/reservation-auth-ui?expand=1
*Create pull request*, Alperen inceler, **Create a merge commit**.

### 3.3 Alperen (Sena'nın PR'ı birleşince)

```bash
SRC=~/smart-ev-charging-network
git clone https://github.com/giskrtlc/smart-ev-charging-network.git ~/ev-repo
cd ~/ev-repo
git checkout -b feature/charging-billing
cp -R "$SRC/charging-service" "$SRC/billing-service" "$SRC/integration-tests" .
cp "$SRC/pom.xml" .
git add pom.xml charging-service/pom.xml charging-service/Dockerfile charging-service/src/main billing-service/pom.xml integration-tests/pom.xml
git commit -m "Add charging service with simulated sessions and transactional outbox"
git add billing-service/Dockerfile billing-service/src/main
git commit -m "Add idempotent billing consumer with dead-letter queue"
git add charging-service/src/test billing-service/src/test integration-tests/src
git commit -m "Add charging, billing and event flow tests"
mkdir -p scripts .github/workflows docs
cp "$SRC/scripts/e2e.sh" scripts/
cp "$SRC/.github/workflows/ci.yml" .github/workflows/
cp "$SRC/docs/charging-billing.md" "$SRC/docs/test-report.md" docs/
git add scripts .github
git update-index --chmod=+x scripts/e2e.sh
git commit -m "Add end-to-end script and CI workflow"
git add docs/charging-billing.md docs/test-report.md
git commit -m "Document charging, billing and test results"
./mvnw -B verify
git push -u origin feature/charging-billing
```

PR: https://github.com/giskrtlc/smart-ev-charging-network/compare/main...feature/charging-billing?expand=1
*Create pull request*. Alttaki CI kontrolleri **yeşil** olunca Mehmet inceler, **Create a merge commit**.

## 4. Son kontrol (herkes)

Docker Desktop açıkken:

```bash
cd ~/ev-repo
git checkout main
git pull
git shortlog -sn
docker compose up --build
```

`git shortlog` çıktısında üç isim de görünmeli. Arayüz http://localhost:3000 adresinde açılır. Durdurmak için `Ctrl+C`,
sonra `docker compose down`.

## Bir şey ters giderse

| Hata | Çözüm |
|---|---|
| `Permission ... denied` / 403 | Daveti kabul etmediniz ya da başka hesapla giriş yaptınız (`gh auth status`) |
| `destination path ... already exists` | `~/ev-repo` eski bir denemeden kalmış; klasörün adını değiştirip tekrar clone edin |
| `push` reddedildi (`fetch first`) | Repoya README eklenmiş ya da sıra atlanmış; `--force` kullanmayın, hata mesajını gruba gönderin |
| `./mvnw` Java hatası | `java -version` 21 göstermeli |

## 5. Sunumda vurgulanacak noktalar

### Mehmet

1. Gateway tek giriş noktasıdır: yönlendirme, CORS; `/internal` yolları dışarı açılmaz; servis kapalıysa 503.
2. İstasyon filtreleme (konum, soket tipi, müsaitlik) ve boş veritabanında örnek veri ekleme.
3. Docker Compose: servis başına ayrı PostgreSQL ve ayrı ağ, healthcheck ve `depends_on`.
4. `common-lib`: tek tip hata formatı (RFC 7807).

### Sena

1. Kimlik doğrulama: parola BCrypt ile saklanır, auth-service JWT (HS256) üretir, her servis token'ı kendisi doğrular.
2. Station'a `RestClient` ile senkron çağrı: zaman aşımı, sınırlı retry, servis kapalıysa 503.
3. Çift rezervasyon iki katmanda engellenir: uygulama kontrolü ve PostgreSQL exclusion constraint.
4. React akışı: giriş, istasyon, rezervasyon, şarj, fatura; istekler yalnızca gateway üzerinden gider.

### Alperen

1. `ChargingSessionCompleted`: yayınlayan, tüketenler, alanlar ve neden asenkron olduğu.
2. Transactional outbox: RabbitMQ kapalıyken olay kaybolmaz; publisher confirm; en az bir kez teslimat.
3. Idempotent faturalama: `session_id` unique constraint; aynı olay ikinci fatura üretmez.
4. Retry sonrası dead-letter queue ve bunun yönetim arayüzünden gösterilmesi.

## 6. Akademik dürüstlük

Ödev, yapay zekâyı yardımcı olarak kullanmaya izin veriyor, bireysel katkıyı ayrıca puanlıyor (%5) ve herkesin kendi
bölümünü açıklayabilmesini istiyor. Bu kod yapay zekâ yardımıyla hazır yazıldı; dosyaları paylaşmak kimin yazdığını
göstermez. Herkes kendi bölümünü okuyup çalıştırsın ve üstüne kendi değişikliklerini ayrı commit'lerle eklesin.
