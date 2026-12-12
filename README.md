# 🍽️ Restoran İdarəetmə Sistemi

![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.4-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Neon-blue)
![License](https://img.shields.io/badge/License-MIT-yellow)

**Full-stack Spring Boot** restoran idarəetmə platforması — müştəri tərəfi (menyu, onlayn sifariş, masa rezervasiyası, əlaqə) ilə təhlükəsizliyi təmin edilmiş admin idarəetmə panelini bir yerdə birləşdirir.

🔗 **Canlı Demo:** [spring-boot-project-em4j.onrender.com](https://spring-boot-project-em4j.onrender.com)

---

## 📌 Layihə haqqında

Bu layihə real bir restoran biznesi üçün hazırlanmış tətbiqdir. Müştəri tərəfi (məhsul kataloqu, onlayn sifariş, masa rezervasiyası, əlaqə) admin idarəetmə paneli ilə inteqrasiya olunub. Admin paneli Spring Security ilə qorunur.

**Müştəri login olmur.** Sayta daxil olub birbaşa menyudan sifariş verə, masa rezerv edə və mesaj göndərə bilər. Login yalnız admin panelə (`/admin/**`) daxil olmaq üçündür.

Layihə DTO/Entity ayrımı, servis-yönümlü arxitektura, verilənlər bazası səviyyəsində optimallaşdırılmış sorğular və CSRF-qorunmuş formalarla təhlükəsizlik yönümlü inkişaf prinsiplərinə əsaslanır.

## ✨ Xüsusiyyətlər

### 🧑‍🍳 Müştəri tərəfi (login tələb olunmur)
- **Məhsul kataloqu** — Cloudinary üzərindən şəkil saxlama, kateqoriyalar
- **Onlayn sifariş & səbət** — səbət brauzerdə (`localStorage`) saxlanılır, sifariş `POST /api/orders` ilə göndərilir. Sifarişdən sonra sessiyadakı sifariş ID-si ilə sifariş səhifəsi açılır
- **Nağd ödəniş** — çatdırılma zamanı, aktivdir
- **Kart ilə ödəniş (Portmanat)** — kod hazırdır (HMAC-SHA256 imza doğrulaması, `transactionId` əsaslı callback, idempotent status yeniləmə), lakin real Portmanat məlumatları və sənədlərinə uyğunlaşdırma gözlənildiyi üçün menyuda hələlik söndürülüb
- **Masa rezervasiyası** — tarix/saat seçimi, iş saatı və bağlı gün yoxlaması, restoran tutumuna (capacity) görə yoxlama, admin və müştəri e-poçt bildirişi
- **Əlaqə formu** — müştəri müraciətləri bazaya yazılır, adminə e-poçt bildirişi göndərilir
- **Spam qorunması** — `/contact`, `/book-a-table` və `/api/orders` üçün IP əsaslı sorğu limiti (10 dəqiqədə 5 sorğu)
- **Dinamik statistika sayğacları** — ana səhifədə real bazadan gələn müştəri/rezervasiya/məhsul sayları

### 🔐 Admin paneli (`/admin/**`, yalnız `ADMIN` rolu)

| Modul | Ünvan | Funksionallıq |
|---|---|---|
| Dashboard | `/admin` | Ümumi say göstəriciləri, bütün modullara keçid |
| Məhsullar | `/admin/products` | CRUD, şəkil yükləmə, ad/təsvir/kateqoriyaya görə axtarış |
| Müştərilər (CRM) | `/admin/clients` | CRUD, validasiyalı forma, təkrar e-poçt yoxlaması, axtarış |
| Sifarişlər | `/admin/orders` | Siyahı, detallar, status yeniləmə |
| Rezervasiyalar | `/admin/reservations` | Status üzrə filtrasiya və yeniləmə |
| Əlaqə mesajları | `/admin/contacts` | Daxil olan müraciətlərin siyahısı və silinməsi |
| Statistika | `/admin/statistics` | Sifariş/rezervasiya statusu üzrə bölgü, ümumi gəlir (ödənilmiş və çatdırılmış sifarişlər) |

## 🛠️ Texnologiyalar

| Kateqoriya | Texnologiya |
|---|---|
| Backend | Java 17, Spring Boot 3.5.4 |
| Verilənlər bazası | PostgreSQL (Neon), Spring Data JPA / Hibernate |
| Təhlükəsizlik | Spring Security (CSRF, BCrypt, rol-əsaslı icazələr) |
| Frontend | Thymeleaf, HTML5, CSS3, Bootstrap 5, JavaScript |
| Şəkil saxlama | Cloudinary |
| E-poçt | Brevo (HTTP API) |
| Ödəniş | Portmanat (HMAC-SHA256 imza doğrulaması, aktivləşdirilməyi gözləyir) |
| Konteynerləşdirmə | Docker (çox mərhələli build) |
| Deployment | Render (backend), Neon (PostgreSQL) |
| Build aləti | Maven |

> **Qeyd:** E-poçt xidməti əvvəlcə Gmail SMTP ilə işləyirdi, lakin Render-in pulsuz planı SMTP portlarına (587) çıxışı blokladığı üçün Brevo-nun HTTP API-sinə keçirilib.

## 📂 Layihə strukturu

```
src/main/java/com/myapp/myapp/
├── configs/          # Security, Cloudinary, ModelMapper konfiqurasiyaları, sorğu limiti filtri
├── controllers/      # MVC və REST endpoint-lər (front + admin)
├── dtos/             # Data Transfer Object-lər (validasiya annotasiyaları ilə)
├── exceptions/       # Xəta idarəetməsi (OrderController üçün)
├── models/           # JPA Entity-lər və enum-lar
├── repositories/     # Spring Data JPA repository-ləri
└── services/         # Biznes məntiqi (interfeys + implementasiya)

src/main/resources/
├── templates/
│   ├── front/        # Müştəri tərəfi səhifələri (+ fragments/header, fragments/footer)
│   └── admin/        # Admin paneli (products, clients, orders, reservations, contacts, statistics, checkout)
└── static/assets/    # CSS, JS, şəkillər
```

## 🔒 Təhlükəsizlik

- Admin `POST` sorğuları CSRF token ilə qorunur. Müştəri formaları (`/contact`, `/book-a-table`, `/api/orders`) CSRF istisnasındadır və IP əsaslı sorğu limiti ilə qorunur.
- Parollar BCrypt ilə hash-lənir, admin istifadəçisi verilənlər bazasında saxlanılır.
- `/admin/**` və `GET /api/orders`, `GET /api/orders/**` yalnız `ADMIN` rolu üçündür.
- Ödəniş callback-ləri HMAC-SHA256 imza doğrulaması ilə qorunur. **`PORTMANAT_SECRET_KEY` təyin olunmayıbsa, callback həmişə rədd edilir** (təhlükəsiz davranış). Yəni açar olmadan heç bir sifariş `PAID` ola bilməz.
- Admin e-poçt bildirişlərində istifadəçi mətni HTML-ə qarşı escape olunur.
- Şəkil yükləmə: tip və faylın ilk baytları (magic bytes) serverdə yoxlanılır.

## ⚙️ Lokal quraşdırma

1. Repo-nu klonla:
```bash
git clone https://github.com/ismayanar27-sys/spring-boot-project.git
cd spring-boot-project
```

2. PostgreSQL-də yeni baza yarat.

3. Environment variable-ları təyin et:

```bash
# Verilənlər bazası (VACİB)
DATABASE_URL=jdbc:postgresql://...
DATABASE_USERNAME=...
DATABASE_PASSWORD=...

# Cloudinary (şəkil saxlama, VACİB)
CLOUDINARY_CLOUD_NAME=...
CLOUDINARY_API_KEY=...
CLOUDINARY_API_SECRET=...

# Brevo (e-poçt bildirişləri, VACİB)
BREVO_API_KEY=...
BREVO_SENDER_EMAIL=...   # Brevo-da təsdiqlənmiş göndərən ünvan
ADMIN_EMAIL=...          # VACİB: təyin olunmasa tətbiq başlamır

# Portmanat (kart ödənişi, könüllü — boş buraxıla bilər)
PORTMANAT_MERCHANT_ID=...
PORTMANAT_SECRET_KEY=...
```

> **Portmanat:** açar və ya merchant ID boşdursa, kart ödənişi işləmir (callback rədd edilir, ödəniş başladılmır). Nağd ödəniş bundan təsirlənmir.

4. Admin istifadəçisi `users` cədvəlində saxlanılır və `CustomUserDetailsService` vasitəsilə oxunur. İlkin admin hesabını birbaşa bazada yaratmaq lazımdır: `username`, BCrypt ilə hash-lənmiş `password` və `role` (`ADMIN` və ya `ROLE_ADMIN`).

5. Tətbiqi işə sal:
```bash
./mvnw spring-boot:run
```

Tətbiq `http://localhost:8080` ünvanında açılacaq. Admin panelə `http://localhost:8080/login` ünvanından daxil olunur.

> **Qeyd:** Layihədəki `MyappApplicationTests` real mühit (baza, açarlar) tələb edir. Lokal build üçün `./mvnw package -DskipTests` istifadə et.

## 🐳 Docker ilə işə salma

```bash
docker build -t restoran-app .
docker run -p 8080:8080 --env-file .env restoran-app
```

> `.env` faylını heç vaxt git-ə əlavə etmə (`.gitignore`-da olmalıdır).

## 🗺️ Gələcək planlar

- [ ] Real Portmanat məlumatları ilə kart ödənişinin aktivləşdirilməsi (merchant ID, rəsmi ödəniş ünvanı və imza formatı)
- [ ] Əlaqə/statistika modullarına e-poçt export funksiyası
- [ ] Aşpazlar üçün admin modulu (hazırda aşpaz məlumatı ana səhifədə statikdir)
- [ ] Sosial media: Instagram linki əlavə olunub, digər hesablar real linklə əlavə oluna bilər

## 📄 Lisenziya

Bu layihə [MIT Lisenziyası](LICENSE) altında paylaşılır — sərbəst istifadə, dəyişdirmə və paylaşma hüququ verir, müəllif hüququ bildirişinin qorunması şərti ilə. Ətraflı üçün [LICENSE](LICENSE) faylına bax.

## 👤 Müəllif

**Anar İsmayılov** — Full Stack Developer (Java / Spring Boot)
📧 ismayanar27@gmail.com