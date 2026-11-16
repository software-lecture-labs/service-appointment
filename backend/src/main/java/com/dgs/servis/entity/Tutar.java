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
		Objects.requireNonNull(tutar, alanAdi + " boş olamaz");
		if (tutar.signum() < 0) {
			throw new IllegalArgumentException(alanAdi + " negatif olamaz");
		}
		BigDecimal sade = tutar.stripTrailingZeros();
		if (sade.scale() > ONDALIK_BASAMAK) {
			throw new IllegalArgumentException(
					"%s en fazla %d ondalık basamak içerebilir".formatted(alanAdi, ONDALIK_BASAMAK));
		}
		if (sade.precision() - sade.scale() > TAM_BASAMAK) {
			throw new IllegalArgumentException(
					"%s için tam kısım en fazla %d basamak olabilir".formatted(alanAdi, TAM_BASAMAK));
		}
		return tutar.setScale(ONDALIK_BASAMAK);
	}

}
