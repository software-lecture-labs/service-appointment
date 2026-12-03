package com.dgs.servis.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Kapanan bir iş emri için kesilen fatura. Oluştuktan sonra değiştirilemez: alanların hiçbiri güncellenebilir
 * değildir ve değiştiren metot yoktur. Toplam tutar dışarıdan verilmez, parça ve işçilik tutarından hesaplanır;
 * böylece tutarsız bir toplam yazılamaz.
 *
 * <p>Bir iş emrinin yalnızca bir faturası olabilir (veritabanında {@code UNIQUE}).
 */
@Entity
@Table(name = "fatura")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Fatura {

	/** Veritabanındaki kolon uzunluğuyla aynı olmalı (V301__fatura.sql). */
	private static final int FATURA_NO_UZUNLUGU = 20;

	private static final int KOLON_PRECISION = Tutar.TOPLAM_TAM_BASAMAK + Tutar.ONDALIK_BASAMAK;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "is_emri_id", nullable = false, updatable = false, unique = true)
	private Long isEmriId;

	@Column(name = "fatura_no", nullable = false, updatable = false, unique = true, length = FATURA_NO_UZUNLUGU)
	private String faturaNo;

	@Column(name = "parca_tutari", nullable = false, updatable = false,
			precision = KOLON_PRECISION, scale = Tutar.ONDALIK_BASAMAK)
	private BigDecimal parcaTutari;

	@Column(name = "iscilik_tutari", nullable = false, updatable = false,
			precision = KOLON_PRECISION, scale = Tutar.ONDALIK_BASAMAK)
	private BigDecimal iscilikTutari;

	@Column(name = "toplam_tutar", nullable = false, updatable = false,
			precision = KOLON_PRECISION, scale = Tutar.ONDALIK_BASAMAK)
	private BigDecimal toplamTutar;

	@Column(name = "kesim_zamani", nullable = false, updatable = false)
	private OffsetDateTime kesimZamani;

	public Fatura(Long isEmriId, String faturaNo, BigDecimal parcaTutari, BigDecimal iscilikTutari,
			OffsetDateTime kesimZamani) {
		this.isEmriId = Objects.requireNonNull(isEmriId, "İş emri numarası boş olamaz");
		this.faturaNo = gecerliFaturaNo(faturaNo);
		this.parcaTutari = Tutar.dogrula(parcaTutari, "Parça tutarı", Tutar.TOPLAM_TAM_BASAMAK);
		this.iscilikTutari = Tutar.dogrula(iscilikTutari, "İşçilik tutarı", Tutar.TOPLAM_TAM_BASAMAK);
		this.toplamTutar = Tutar.dogrula(this.parcaTutari.add(this.iscilikTutari), "Toplam tutar",
				Tutar.TOPLAM_TAM_BASAMAK);
		this.kesimZamani = Objects.requireNonNull(kesimZamani, "Kesim zamanı boş olamaz");
	}

	private static String gecerliFaturaNo(String faturaNo) {
		Objects.requireNonNull(faturaNo, "Fatura numarası boş olamaz");
		String temiz = faturaNo.strip();
		if (temiz.isEmpty()) {
			throw new IllegalArgumentException("Fatura numarası boş olamaz");
		}
		if (temiz.length() > FATURA_NO_UZUNLUGU) {
			throw new IllegalArgumentException(
					"Fatura numarası en fazla %d karakter olabilir".formatted(FATURA_NO_UZUNLUGU));
		}
		return temiz;
	}

}
