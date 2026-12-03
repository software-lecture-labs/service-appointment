# service-appointment

Otomotiv yetkili servisleri için servis yönetim sistemi. Müşteriler araçları için randevu alır, servis danışmanı iş emri açar, kullanılan parçalar stoktan düşülür ve iş emri kapanırken fatura kesilir.

> Dönem projesi. Java ile katmanlı mimaride geliştirilmektedir.

## Ekip

İş modüllere göre bölünmüştür. Her üye kendi modüllerinin backend (API) tarafını geliştirir.

| Üye | Modüller |
|---|---|
| Gökçe Su Aksoy | Parça (stok), İş Emri, Fatura, iş emri kapatma transaction'ı |
| Sevinç Sude Eker | Müşteri, Araç, Randevu |

## Teknolojiler

**Backend:** Java 21, Spring Boot 4, Spring Data JPA, PostgreSQL, Flyway, springdoc (Swagger), Testcontainers
**Arayüz:** Ayrı bir ön yüz yoktur. API, Swagger UI (`/swagger-ui.html`) üzerinden tarayıcıdan denenebilir.
**Application Server:** Apache Tomcat (WAR deploy)

## Teknoloji seçimleri ve gerekçeleri

Her teknolojiyi projenin gerçek ihtiyacına göre seçtik. Seçtiğimiz her aracın bir maliyeti var. Bu maliyeti karşılamayacak araçları bilerek kullanmadık.

| Teknoloji | Neden seçtik | Maliyeti / dikkat edilmesi gereken |
|---|---|---|
| **Spring Boot** | Java ekosisteminde REST API, veritabanı erişimi, doğrulama ve transaction yönetimini hazır sunuyor. Kurumsal projelerde yaygın kullanılıyor. | Arka planda çok şey otomatik çalıştığı için ne yaptığını bilmeden kullanmak hatalara yol açabilir. Uygulamanın açılış süresi ve bellek kullanımı sade bir Java uygulamasından fazla. |
| **PostgreSQL** (ilişkisel veritabanı) | Verimiz ilişkisel: müşteri → araç → iş emri → kalem → fatura. Stok düşümü ve faturalama gibi işlemlerin ya hep birlikte ya hiç gerçekleşmesi (ACID transaction) gerekiyor. Açık kaynak ve ücretsiz. | Ayrı bir sunucu olarak çalıştırılması, yedeklenmesi ve şemanın yönetilmesi gerekiyor. |
| **Spring Data JPA / Hibernate** | Tekrar eden SQL kodunu azaltıyor, entity'ler üzerinden çalışmayı sağlıyor. | Yanlış kullanılırsa gereksiz sorgular üretebilir (N+1 problemi). Bu yüzden `open-in-view` kapalı, şemayı da Hibernate değil Flyway yönetiyor. |
| **Flyway** | Veritabanı şemasının her değişikliği versiyonlu bir SQL dosyası olarak repoda duruyor. Herkesin veritabanı aynı şemaya sahip oluyor. | Çalıştırılmış bir migration dosyası sonradan değiştirilemez, düzeltme için yeni bir dosya yazmak gerekiyor. İki kişinin aynı versiyon numarasını kullanmaması gerekiyor. Kural: yeni her migration, `develop` dalındaki en büyük sürümden büyük bir numara alır. `V100`–`V205` başlangıçtaki modül aralıklarıdır (Gökçe `V1xx`, Sude `V2xx`); bundan sonra herkes sıradaki numarayı kullanır. Sebebi: Flyway, en son uygulanan sürümden küçük numaralı yeni bir migration'ı reddeder. |
| **Optimistic locking** (`@Version`) | Aynı parçanın stoğunu aynı anda güncelleyen iki işlemden birinin değişikliğinin kaybolmasını engelliyor. Veritabanında kilit tutmadığı için performansı düşürmüyor. | Çakışma olursa işlem hata alır ve tekrar denenmesi gerekir. Çakışmanın sık olduğu yerlerde uygun değil. |
| **Apache Tomcat** (WAR) | Hocanın istediği "Application Server üzerinden yayın" şartını karşılıyor. Hafif, yaygın ve ücretsiz. | WildFly gibi tam bir Jakarta EE sunucusunun sunduğu bazı özellikler (EJB, JMS) yok. Bu projede bunlara ihtiyacımız yok. |
| **Docker / Docker Compose** | Veritabanını tek komutla ve herkesin bilgisayarında aynı sürümle çalıştırıyor. "Bende çalışıyordu" sorununu azaltıyor. | Docker Desktop'ın kurulu ve açık olması gerekiyor, bilgisayarda ek bellek tüketiyor. |
| **Testcontainers** | Entegrasyon testleri sahte bir veritabanında değil, canlıdaki ile aynı PostgreSQL sürümünde çalışıyor. | Testler daha yavaş çalışıyor ve Docker gerektiriyor. |
| **springdoc (Swagger UI)** | API dokümantasyonu koddan otomatik üretiliyor ve tarayıcıdan denenebiliyor. Ayrı bir ön yüz olmadığı için API'yi göstermenin ana yolu bu. | Canlı ortamda herkese açık bırakılırsa API'nin yapısını dışarıya gösterir. Canlıda kapatılması veya korunması gerekir. |
| **Lombok** | Getter ve constructor gibi tekrar eden kodları azaltıyor. | Derleme zamanında kod ürettiği için IDE'de eklentisinin kurulu olması gerekiyor. |

### Loglama politikası

Loglama için Spring Boot'un varsayılanı olan **SLF4J + Logback** kullanılır. Ek bir kütüphane veya sunucu gerektirmez. Hataların log seviyesi tek bir soruya göre belirlenir: **"Birinin bir şey yapması gerekiyor mu?"**

| Seviye | Anlamı | Örnek | Stack trace |
|---|---|---|---|
| **ERROR** | Hemen müdahale gerekiyor | Beklenmeyen hata (500). Entity'lerdeki `IllegalArgumentException` de buraya girer: kullanıcı verisi önce DTO doğrulamasından (`@Positive` gibi) geçtiği için entity'deki kontrol "son savunma hattıdır". Tetiklenirse bir doğrulama atlanmıştır, yani programlama hatasıdır. | Var |
| **WARN** | Sistem toparladı ama sebebi incelenmeli | Veri bütünlüğü ihlali: servis kontrolünün kaçırdığı bir durum (eşzamanlı istek, eksik doğrulama) | Yok, sadece kök neden |
| **INFO** | Önemli iş olayı, müdahale gerekmiyor | İş kuralı reddi (409): yetersiz stok, stok üst sınırı aşıldı, kayıt zaten var, eşzamanlı güncelleme | Yok |
| **DEBUG** | İstemcinin hatalı isteği, normal akış | Doğrulama hatası (400), bozuk istek (400), kayıt/adres bulunamadı (404), desteklenmeyen yöntem (405) | Yok |

Stack trace yalnızca ERROR seviyesinde basılır. Beklenen hatalarda stack trace yeni bilgi vermez ama log hacmini büyütür. Bu kural `GlobalExceptionHandler` içinde uygulanır ve `GlobalExceptionHandlerTest` ile doğrulanır.

### Bilerek kullanmadıklarımız

| Teknoloji | Neden kullanmadık |
|---|---|
| **Elasticsearch / ELK** | Bu projenin log hacmi küçük. Elasticsearch ayrı bir küme, ciddi bellek ve depolama ister. Bilinçsiz loglama yapılırsa bu limitler hızla aşılabilir ve maliyet artar. Bizim için Spring Boot'un varsayılan loglaması (SLF4J + Logback ile konsol ve dosya) yeterli. Arama ihtiyacını da PostgreSQL sorguları karşılıyor. |
| **Redis (önbellek)** | Veri hacmi ve trafik düşük. Önbellek eklemek, önbellekteki verinin eskimesi (tutarlılık) gibi ek bir sorun getirir. |
| **Kafka / RabbitMQ** | Modüller aynı uygulama içinde ve senkron çalışıyor. Mesaj kuyruğu, ihtiyacımız olmayan bir altyapı ve işletim yükü getirir. |
| **Ön yüz (Thymeleaf / React)** | Dönem projesinin kriterleri arasında yok ve elimizdeki süre sınırlı. Süreyi transactional işleme, testlere, statik kod analizine ve Application Server yayınına ayırmayı seçtik. Gerekirse API, Swagger UI üzerinden denenebilir. |
| **Giriş ve yetkilendirme (Spring Security)** | Dönem projesinin kriterleri arasında yok. Süreyi transactional işleme, testlere, statik kod analizine ve Application Server yayınına ayırmayı seçtik. API şu an kimlik doğrulaması istemez, canlıya alınacaksa eklenmesi gerekir. |
| **Mikroservis mimarisi** | İki kişilik ekip ve tek bir iş alanı için gereksiz karmaşıklık. Katmanlı bir monolit, transaction'ı tek veritabanında güvenle yönetmemizi sağlıyor. Mikroservislerde aynı işlem dağıtık transaction gerektirirdi. |

## Çalışma düzeni (Git)

```
feature/*  →  develop  →  main
```

- Her iş kendi `feature/...` dalında geliştirilir.
- İş bitince `develop` dalına Pull Request açılır ve diğer üye inceleyip onaylar.
- `develop` test edilip kararlı hale gelince `main`'e birleştirilir. `main` her zaman çalışan sürümdür.
- `main` ve `develop` dallarına doğrudan push yapılmaz.
- Commit'ler küçük ve anlamlıdır. Her commit tek bir değişikliği anlatır (Conventional Commits: `feat:`, `fix:`, `test:`, `docs:`).

## Proje yapısı

```
service-appointment/
├── backend/            Spring Boot REST API
├── docker-compose.yml  Yerel geliştirme ortamı (PostgreSQL)
└── README.md
```

## Mimari

Backend katmanlı mimari ile geliştirilmektedir:

```
controller  →  service (arayüz + implementasyon)  →  repository  →  PostgreSQL
                    │
                 entity / dto / mapper
```

- **controller:** HTTP isteklerini karşılar, yalnızca service arayüzlerine bağımlıdır.
- **service:** İş kuralları ve transaction sınırları burada tanımlanır.
- **repository:** Spring Data JPA ile veri erişimi.
- **exception:** Uygulamaya özel hatalar ve tek tip hata yanıtı.

### Neden katmanlı mimari?

**Seçtik, çünkü:** iş akışı net ve CRUD ağırlıklı (randevu, iş emri, stok, fatura). Katmanlı yapı iki kişilik ekipte işi modüllere bölmeyi kolaylaştırdı: her katmanın sorumluluğu belli, ekip üyeleri birbirinin dosyasına dokunmadan çalışabiliyor. Transaction sınırı service katmanında olduğu için iş emrini kapatma gibi çok adımlı işlemler tek yerde ve tek transaction'da yönetiliyor. Spring Boot de bu yapıyı doğrudan destekliyor.

**Değerlendirdiğimiz alternatifler:**

| Alternatif | Neden seçmedik |
|---|---|
| **Heksagonal (ports and adapters) mimari** | Alan mantığını dış dünyadan tamamen ayırmak için güçlü, ama bu projede dış sistem çeşitliliği yok (tek veritabanı, tek REST arayüzü). Ek port/adapter sınıfları faydadan çok kod ve öğrenme yükü getirirdi. |
| **Tek katman (controller doğrudan repository'yi çağırır)** | Küçük projede en hızlısı, ama iş kuralları ve transaction sınırı controller'a dağılır, birim test için HTTP katmanı gerekir. |
| **Mikroservis** | İki kişilik ekip ve tek iş alanı için gereksiz karmaşıklık. Aynı işlem dağıtık transaction gerektirirdi (ayrıntı "Bilerek kullanmadıklarımız" bölümünde). |

**Bedeli:** Katmanlar arası dönüşüm (entity ↔ DTO) için ek kod yazılıyor. Service katmanı büyürse içinde çok fazla iş kuralı toplanabilir; bunu entity'lerin kendi kurallarını kendisinin denetlemesiyle (örneğin `Parca` stoğu eksiye düşürmez) dengelemeye çalışıyoruz.

## SOLID ilkeleri

Her ilke için projeden gerçek bir örnek veriyoruz. Uymadığımız ya da zayıf kaldığımız yeri de açıkça yazdık.

| İlke | Projedeki karşılığı |
|---|---|
| **S: Tek sorumluluk** | Her sınıf tek iş yapar. `ParcaServiceImpl` iş kurallarını yürütür, `ParcaMapper` entity ↔ DTO dönüşümünü, `ParcaRepository` veri erişimini, `GlobalExceptionHandler` hataları HTTP yanıtına çevirmeyi üstlenir. Controller'da iş kuralı yoktur. |
| **O: Açık/kapalı** | Yeni bir hata türü eklemek için `GlobalExceptionHandler`'ı değiştirmek gerekmez. Tüm uygulama hataları `UygulamaException` sınıfından türer ve kendi HTTP durumunu ve hata kodunu taşır (örneğin `KayitBulunamadiException`, `YetersizStokException`). Yeni bir alt sınıf yazmak yeterlidir. |
| **L: Liskov yerine geçme** | Projede kalıtım bilerek az kullanılır. Tek gerçek kalıtım hiyerarşisi `UygulamaException` ve alt sınıflarıdır. `GlobalExceptionHandler`, hangi alt sınıf gelirse gelsin `UygulamaException` olarak işler ve davranışı bozulmaz. Entity'ler arasında kalıtım yoktur, bu ilkenin ihlal edilebileceği başka bir yer yoktur. |
| **I: Arayüz ayırma** | Her modülün kendine ait küçük bir service arayüzü vardır (`ParcaService`, `MusteriService`, `AracService`, `RandevuService`). Bir controller yalnızca kendi modülünün arayüzüne bağlıdır, kullanmadığı metotları görmez. |
| **D: Bağımlılığı tersine çevirme** | Controller'lar somut sınıfa değil service arayüzüne bağlıdır. Bağımlılıklar constructor ile verilir (alan enjeksiyonu yok). Bu sayede `ParcaServiceImplTest` servisi Spring ve veritabanı olmadan, sahte repository ile test edebilir. |

**Zayıf kaldığımız yer:** Service arayüzlerinin tek bir implementasyonu var. Arayüz ayrımı şu an esnekliği değil, test edilebilirliği ve bağımlılık yönünü sağlıyor; ikinci bir implementasyon yazmayı gerektiren bir ihtiyacımız çıkmadı.

## Çalıştırma

Gereksinimler: Java 21, Docker. Maven kurmanız gerekmez, projede Maven Wrapper (`mvnw`) bulunur.

```bash
# 1. Veritabanını başlat
docker compose up -d

# 2. Backend'i çalıştır
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

- API dokümantasyonu: http://localhost:8080/swagger-ui.html
- Sağlık kontrolü: http://localhost:8080/actuator/health

Varsayılan veritabanı ayarları `.env.example` dosyasındadır. Değiştirmek için dosyayı `.env` olarak kopyalayın.

### Tomcat üzerinde çalıştırma (Application Server)

Uygulama bir WAR dosyası olarak paketlenir ve Apache Tomcat 11'e yayınlanır. Spring Boot 4 (Spring 7) Servlet 6.1 gerektirdiği için Tomcat 10 değil 11 kullanılır. Tek komut yeterlidir:

```bash
docker compose --profile tomcat up --build
```

`backend/Dockerfile` iki aşamalıdır: önce Maven ile WAR derlenir, sonra WAR `ROOT.war` adıyla Tomcat'in `webapps` klasörüne konur. Böylece uygulama `/` adresinde yayınlanır. Veritabanı bağlantısı `docker-compose.yml` içindeki ortam değişkenleriyle verilir. Adresler yukarıdakiyle aynıdır (`http://localhost:8080/swagger-ui.html`). Durdurmak için `docker compose --profile tomcat down`.

`ServletInitializer` sınıfı, WAR'ın Tomcat içinde Spring'i başlatmasını sağlar. `spring-boot-starter-tomcat` bağımlılığı `provided` kapsamındadır: gömülü Tomcat WAR'a konmaz, sunucunun kendi Tomcat'i kullanılır.

## Testler

```bash
cd backend
./mvnw verify
```

Entegrasyon testleri Testcontainers ile gerçek bir PostgreSQL üzerinde çalışır, bu yüzden Docker'ın açık olması gerekir.

Aynı komut GitHub Actions üzerinde (`.github/workflows/ci.yml`) her pull request'te ve `develop`/`main`'e giden her push'ta otomatik çalışır. Testler kırmızıysa PR'ın "Checks" bölümünde görünür, böylece bozuk kod fark edilmeden birleşmez. Hata durumunda test raporları 7 gün boyunca indirilebilir.

### Test kapsaması ve statik analiz

`./mvnw verify` komutu JaCoCo ile test kapsama raporunu da üretir: `backend/target/site/jacoco/jacoco.xml` (ve aynı klasörde `index.html`). Sonar bu raporu otomatik okur.

Ölçüm (1 Aralık 2026, `develop` dalı, 339 test, hepsi geçti): satır kapsaması %96,6 (308/319), komut kapsaması %95,7, dal kapsaması %78,1. Eksik kalan yerlerin çoğu entity ve istek sınıflarındaki doğrulama dalları ile uygulama başlatma sınıflarıdır.

Statik analizi yerelde denemek için Docker'da bir SonarQube çalıştırılıp tarama yapılabilir:

```bash
docker run -d --name sonarqube -p 9000:9000 sonarqube:community
cd backend
./mvnw verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar -Dsonar.host.url=http://localhost:9000 -Dsonar.token=<token>
```

Yerel SonarQube taramasında (JaCoCo eklenmeden önce, iş emri API dalıyla birlikte) Quality Gate geçti. Reliability, Security, Maintainability ve Security Review A, hata, güvenlik açığı, code smell ve hotspot 0 çıktı. Bu sonuç ilgili tarama anına aittir, kod değiştikçe yeniden ölçülmelidir.

## Transactional işlem

Projedeki transactional işlem **iş emrini kapatmaktır** (`IsEmriService.kapat`, `POST /api/is-emirleri/{id}/kapat`). Üç adım tek bir veritabanı transaction'ı içinde yapılır:

1. İş emri kapalı duruma geçer.
2. İş emrindeki her kalemin parça stoğu adedi kadar düşülür.
3. Fatura kesilir (parça tutarı + işçilik ücreti).

Herhangi bir adım başarısız olursa (örneğin bir parçanın stoğu yetersizse) hiçbiri kalıcı olmaz: stoklar, iş emri ve fatura işlem öncesindeki hâlinde kalır.

**Eşzamanlı isteklere karşı:**
- İş emri satırı `SELECT ... FOR UPDATE` ile kilitlenir. Aynı iş emri aynı anda iki kez kapatılmak istenirse ikincisi bekler, ilkinin kapattığını görür ve reddedilir. Faturada `is_emri_id` için `UNIQUE` kısıtı da son güvence olarak durur.
- Parçalar `id` sırasıyla kilitlenir. İki iş emri aynı parçaları ters sırada istese de deadlock oluşmaz.
- Stok eksiye düşemez. İki iş emri aynı son stoğu isterse biri başarılı olur, diğeri "yetersiz stok" (409) alır.

**Bilerek yapmadıklarımız:**
- Parça iş emrine eklenirken stok düşülmez ve kontrol edilmez. Stok yalnızca iş emri kapanırken düşer. Bu yüzden stoktan fazla parça eklenebilir, kapatma anında 409 döner. Böylece iş emri açıkken stok boşuna bloke edilmez.
- Fatura numarası (`F-<yıl>-<6 hane>`) bir veritabanı sırasından üretilir. İşlem geri alınırsa numarada boşluk kalabilir, numaralar ardışık olmak zorunda değildir.

Bu davranışlar `IsEmriKapatmaIntegrationTest` ile gerçek PostgreSQL üzerinde sınanır: geri alma, ikinci kapatmanın reddi, aynı iş emrinin eşzamanlı kapatılması, aynı son stoğu isteyen iki iş emri ve ters sırada parça isteyen iş emirleri. Deadlock testi bir duman testidir; parça kilitleme sırasının doğruluğu ayrıca `ParcaRepository` testiyle sabitlenmiştir.
