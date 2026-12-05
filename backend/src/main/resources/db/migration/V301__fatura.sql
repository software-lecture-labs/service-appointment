-- Fatura numaraları bu sıradan üretilir. Sıra, geri alınan işlemlerde numara atlayabilir (boşluksuz
-- numaralandırma gerekirse ayrı bir çözüm gerekir); numaranın benzersiz olması yeterlidir.
CREATE SEQUENCE fatura_no_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE fatura (
    id              BIGSERIAL      PRIMARY KEY,
    is_emri_id      BIGINT         NOT NULL REFERENCES is_emri (id),
    fatura_no       VARCHAR(20)    NOT NULL,
    -- Toplamlar geniş tutulur: tek kalem ~10^16 olabilir, kalem sayısının sabit sınırı yok.
    parca_tutari    NUMERIC(30, 2) NOT NULL,
    iscilik_tutari  NUMERIC(30, 2) NOT NULL,
    toplam_tutar    NUMERIC(30, 2) NOT NULL,
    kesim_zamani    TIMESTAMPTZ    NOT NULL,
    -- Bir iş emri bir kez faturalanır: iş emri iki kez kapatılmaya çalışılsa bile ikinci fatura oluşamaz.
    CONSTRAINT uk_fatura_is_emri UNIQUE (is_emri_id),
    CONSTRAINT uk_fatura_no UNIQUE (fatura_no),
    CONSTRAINT ck_fatura_tutarlar CHECK (parca_tutari >= 0 AND iscilik_tutari >= 0),
    CONSTRAINT ck_fatura_toplam CHECK (toplam_tutar = parca_tutari + iscilik_tutari),
    CONSTRAINT ck_fatura_no CHECK (btrim(fatura_no) <> '')
);
