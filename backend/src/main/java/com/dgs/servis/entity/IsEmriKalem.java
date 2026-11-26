package com.dgs.servis.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * İş emrinde kullanılan bir parça ve adedi. Birim fiyat kalem açılırken parçadan kopyalanır: parçanın
 * fiyatı sonradan değişse de bu iş emrinin (ve kesilecek faturanın) tutarı değişmez.
 * Kalemler yalnızca {@link IsEmri#kalemEkle} üzerinden oluşur.
 */
@Entity
@Table(name = "is_emri_kalem")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IsEmriKalem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "is_emri_id", nullable = false, updatable = false)
	@Getter(AccessLevel.NONE)
	private IsEmri isEmri;

	@Column(name = "parca_id", nullable = false, updatable = false)
	private Long parcaId;

	@Column(nullable = false)
	private int adet;

	@Column(name = "birim_fiyat", nullable = false, updatable = false,
			precision = Tutar.TAM_BASAMAK + Tutar.ONDALIK_BASAMAK, scale = Tutar.ONDALIK_BASAMAK)
	private BigDecimal birimFiyat;

	IsEmriKalem(IsEmri isEmri, Long parcaId, int adet, BigDecimal birimFiyat) {
		this.isEmri = isEmri;
		this.parcaId = parcaId;
		this.adet = gecerliAdet(adet);
		this.birimFiyat = birimFiyat;
	}

	void adetEkle(int eklenecek) {
		int yeniAdet;
		try {
			yeniAdet = Math.addExact(adet, gecerliAdet(eklenecek));
		}
		catch (ArithmeticException tasma) {
			throw new IllegalArgumentException(adetSiniriMesaji());
		}
		this.adet = gecerliAdet(yeniAdet);
	}

	/** Adet × birim fiyat. */
	public BigDecimal tutar() {
		return birimFiyat.multiply(BigDecimal.valueOf(adet));
	}

	private static int gecerliAdet(int adet) {
		if (adet <= 0) {
			throw new IllegalArgumentException("Parça adedi pozitif olmalı");
		}
		if (adet > IsEmri.KALEM_ADEDI_UST_SINIRI) {
			throw new IllegalArgumentException(adetSiniriMesaji());
		}
		return adet;
	}

	private static String adetSiniriMesaji() {
		return "Bir parça için en fazla %d adet eklenebilir".formatted(IsEmri.KALEM_ADEDI_UST_SINIRI);
	}

}
