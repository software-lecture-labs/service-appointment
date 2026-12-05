package com.dgs.servis.entity;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Para tutarı kuralı: veritabanındaki {@code NUMERIC(12,2)} kolonlarıyla aynı olmak zorundadır.
 * Parça fiyatı, işçilik ücreti ve kalem fiyatı aynı kuralı kullanır; kural tek yerde durur.
 */
final class Tutar {

	static final int TAM_BASAMAK = 10;
	static final int ONDALIK_BASAMAK = 2;

	/**
	 * Fatura toplamları için geniş kolon ({@code NUMERIC(30,2)}). Tek bir kalem en fazla yaklaşık 10^16
	 * olabilir (1.000.000 adet × en yüksek fiyat) ve kalem sayısının sabit bir sınırı yoktur; toplamın dar
	 * bir kolonda taşmaması için geniş tutulur.
	 */
	static final int TOPLAM_TAM_BASAMAK = 28;

	private Tutar() {
	}

	/**
	 * Veritabanı kolonu fazla ondalık basamağı sessizce yuvarlar (10,005 → 10,01), tam kısmı 10 basamağı
	 * aşan değeri ise "numeric field overflow" hatasıyla reddeder. İkisi de burada anlaşılır bir mesajla
	 * reddedilir. Sonundaki sıfırlar basamak sayılmaz (10,500 geçerlidir). Dönen değer her zaman 2
	 * ondalık basamaklıdır.
	 *
	 * @param alanAdi hata mesajlarında kullanılır (örn. "Birim fiyat")
	 */
	static BigDecimal dogrula(BigDecimal tutar, String alanAdi) {
		return dogrula(tutar, alanAdi, TAM_BASAMAK);
	}

	/** {@link #dogrula(BigDecimal, String)} ile aynı kural, tam kısım basamak sınırı verilen kolona göre. */
	static BigDecimal dogrula(BigDecimal tutar, String alanAdi, int enFazlaTamBasamak) {
		Objects.requireNonNull(tutar, alanAdi + " boş olamaz");
		if (tutar.signum() < 0) {
			throw new IllegalArgumentException(alanAdi + " negatif olamaz");
		}
		BigDecimal sade = tutar.stripTrailingZeros();
		if (sade.scale() > ONDALIK_BASAMAK) {
			throw new IllegalArgumentException(
					"%s en fazla %d ondalık basamak içerebilir".formatted(alanAdi, ONDALIK_BASAMAK));
		}
		if (sade.precision() - sade.scale() > enFazlaTamBasamak) {
			throw new IllegalArgumentException(
					"%s için tam kısım en fazla %d basamak olabilir".formatted(alanAdi, enFazlaTamBasamak));
		}
		return tutar.setScale(ONDALIK_BASAMAK);
	}

}
