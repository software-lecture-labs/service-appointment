-- Numara V300: Gökçe'nin modülleri V100-V199, Sude'nin modülleri V200-V299. Bu tablo Sude'nin tablolarından
-- sonra eklendiği için V300+ aralığında; Flyway, en son uygulanan sürümden küçük numaralı migration'ı reddeder.
-- arac_id için yabancı anahtar bilinçli olarak yok: araç tablosu ayrı bir modülde (Sude).
-- Ayrı bir migration ile eklenecek.
CREATE TABLE is_emri (
    id               BIGSERIAL      PRIMARY KEY,
    arac_id          BIGINT         NOT NULL,
    aciklama         VARCHAR(500)   NOT NULL,
    durum            VARCHAR(20)    NOT NULL,
    iscilik_ucreti   NUMERIC(12, 2) NOT NULL,
    acilis_zamani    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    kapanis_zamani   TIMESTAMPTZ,
    version          BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT ck_is_emri_durum CHECK (durum IN ('ACIK', 'KAPANDI', 'IPTAL')),
    CONSTRAINT ck_is_emri_aciklama CHECK (btrim(aciklama) <> ''),
    CONSTRAINT ck_is_emri_iscilik_ucreti CHECK (iscilik_ucreti >= 0),
    -- Açık iş emrinin kapanış zamanı olmaz; kapanan veya iptal edilenin olmak zorundadır.
    CONSTRAINT ck_is_emri_kapanis CHECK ((durum = 'ACIK') = (kapanis_zamani IS NULL))
);

CREATE INDEX ix_is_emri_arac_id ON is_emri (arac_id);

CREATE TABLE is_emri_kalem (
    id          BIGSERIAL      PRIMARY KEY,
    is_emri_id  BIGINT         NOT NULL REFERENCES is_emri (id) ON DELETE CASCADE,
    parca_id    BIGINT         NOT NULL REFERENCES parca (id),
    adet        INTEGER        NOT NULL,
    -- Kalem eklendiği andaki fiyat saklanır: parçanın fiyatı sonradan değişse de eski kayıtlar bozulmaz.
    birim_fiyat NUMERIC(12, 2) NOT NULL,
    CONSTRAINT uk_is_emri_kalem_parca UNIQUE (is_emri_id, parca_id),
    CONSTRAINT ck_is_emri_kalem_adet CHECK (adet > 0),
    CONSTRAINT ck_is_emri_kalem_birim_fiyat CHECK (birim_fiyat >= 0)
);

CREATE INDEX ix_is_emri_kalem_parca_id ON is_emri_kalem (parca_id);
