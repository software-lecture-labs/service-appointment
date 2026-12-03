package com.dgs.servis.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;

import com.dgs.servis.exception.IsEmriDurumuUygunDegilException;

/**
 * Araca yapılan işi ve kullanılacak parçaları tutar. Parça eklemek stoğu değiştirmez; stok yalnızca
 * iş emri kapanırken düşülür (ayrı bir işlemde, tek transaction içinde).
 *
 * <p>Geçersiz değerler ({@link IllegalArgumentException}) {@link Parca} ile aynı şekilde son savunma hattıdır:
 * kullanıcıdan gelen değerler önce DTO doğrulamasından geçer.
 */
@Entity
@Table(name = "is_emri")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IsEmri {

	/** Veritabanındaki kolon uzunluğuyla aynı olmalı (V300__is_emri.sql). */
	private static final int ACIKLAMA_UZUNLUGU = 500;

	/** Bir kalemdeki adet için makul üst sınır; DTO doğrulamasındaki sınırla aynı olmalı. */
	public static final int KALEM_ADEDI_UST_SINIRI = 1_000_000;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Araç modülü hazır olunca yabancı anahtar eklenecek; şimdilik yalnızca numarasını tutar. */
	@Column(name = "arac_id", nullable = false)
	private Long aracId;

	@Column(nullable = false, length = ACIKLAMA_UZUNLUGU)
	private String aciklama;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private IsEmriDurumu durum;

	@Column(name = "iscilik_ucreti", nullable = false,
			precision = Tutar.TAM_BASAMAK + Tutar.ONDALIK_BASAMAK, scale = Tutar.ONDALIK_BASAMAK)
	private BigDecimal iscilikUcreti;

	@CreationTimestamp
	@Column(name = "acilis_zamani", nullable = false, updatable = false)
	private OffsetDateTime acilisZamani;

	@Column(name = "kapanis_zamani")
	private OffsetDateTime kapanisZamani;

	/** Aynı iş emrini eşzamanlı değiştiren işlemleri yakalamak için (optimistic locking). */
	@Version
	private long version;

	@OneToMany(mappedBy = "isEmri", cascade = CascadeType.ALL, orphanRemoval = true)
	@Getter(AccessLevel.NONE)
	private List<IsEmriKalem> kalemler = new ArrayList<>();

	public IsEmri(Long aracId, String aciklama, BigDecimal iscilikUcreti) {
		this.aracId = Objects.requireNonNull(aracId, "Araç numarası boş olamaz");
		this.aciklama = gecerliAciklama(aciklama);
		this.iscilikUcreti = Tutar.dogrula(iscilikUcreti, "İşçilik ücreti");
		this.durum = IsEmriDurumu.ACIK;
	}

	/** Değiştirilemeyen görünüm döner: kalemler yalnızca {@link #kalemEkle} ile değişir. */
	public List<IsEmriKalem> getKalemler() {
		return Collections.unmodifiableList(kalemler);
	}

	/**
	 * İş emrine parça ekler. Aynı parça zaten varsa yeni satır açılmaz, adetler toplanır (fiyat ilk
	 * eklendiği andaki kalır). Yalnızca açık iş emrine eklenebilir.
	 *
	 * @param birimFiyat parçanın şu anki fiyatı; kalemde saklanır, parça fiyatı sonradan değişse de etkilenmez
	 */
	public void kalemEkle(Long parcaId, int adet, BigDecimal birimFiyat) {
		Objects.requireNonNull(parcaId, "Parça numarası boş olamaz");
		if (durum != IsEmriDurumu.ACIK) {
			throw new IsEmriDurumuUygunDegilException(id, durum.name(), "parça eklenemez");
		}
		BigDecimal fiyat = Tutar.dogrula(birimFiyat, "Birim fiyat");
		kalemler.stream()
				.filter(kalem -> kalem.getParcaId().equals(parcaId))
				.findFirst()
				.ifPresentOrElse(
						mevcut -> mevcut.adetEkle(adet),
						() -> kalemler.add(new IsEmriKalem(this, parcaId, adet, fiyat)));
	}

	/**
	 * İş emrini kapatır: durum {@code KAPANDI} olur, kapanış zamanı yazılır; bundan sonra parça eklenemez.
	 * Yalnızca açık iş emri kapatılabilir; kapanmış veya iptal edilmiş olan tekrar kapatılamaz. Stok düşme ve
	 * fatura kesme bu metodun işi değil, aynı transaction içinde servis tarafından yapılır.
	 */
	public void kapat(OffsetDateTime zaman) {
		Objects.requireNonNull(zaman, "Kapanış zamanı boş olamaz");
		if (durum != IsEmriDurumu.ACIK) {
			throw new IsEmriDurumuUygunDegilException(id, durum.name(), "kapatılamaz");
		}
		this.durum = IsEmriDurumu.KAPANDI;
		this.kapanisZamani = zaman;
	}

	/** Kalemlerin adet × birim fiyat toplamı. Kalem yoksa sıfırdır. */
	public BigDecimal parcaTutari() {
		return kalemler.stream()
				.map(IsEmriKalem::tutar)
				.reduce(BigDecimal.ZERO.setScale(Tutar.ONDALIK_BASAMAK), BigDecimal::add);
	}

	private static String gecerliAciklama(String aciklama) {
		Objects.requireNonNull(aciklama, "İş emri açıklaması boş olamaz");
		String temiz = aciklama.strip();
		if (temiz.isEmpty()) {
			throw new IllegalArgumentException("İş emri açıklaması boş olamaz");
		}
		if (temiz.length() > ACIKLAMA_UZUNLUGU) {
			throw new IllegalArgumentException(
					"İş emri açıklaması en fazla %d karakter olabilir".formatted(ACIKLAMA_UZUNLUGU));
		}
		return temiz;
	}

}
