package com.dgs.servis.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import com.dgs.servis.exception.IsEmriDurumuUygunDegilException;

/**
 * İş emri kuralları belirli örnek değerlere değil, her geçerli değere uyması gereken genel kurallardır;
 * testler sınır değerlerle birlikte her çalışmada yeniden üretilen rastgele değerlerle çalışır.
 */
class IsEmriTest {

	private static final int RASTGELE_DENEME_SAYISI = 20;

	private static long rastgeleId() {
		return ThreadLocalRandom.current().nextLong(1, 1_000_000);
	}

	private static int rastgeleAdet() {
		return ThreadLocalRandom.current().nextInt(1, 1_000);
	}

	private static BigDecimal rastgeleTutar() {
		return BigDecimal.valueOf(ThreadLocalRandom.current().nextLong(0, 10_000_000), 2);
	}

	private static IsEmri acikIsEmri() {
		return new IsEmri(rastgeleId(), "Periyodik bakım", rastgeleTutar());
	}

	/** Rastgele (adet, birim fiyat) çiftleri ve sınır değerleri. */
	static Stream<Arguments> adetVeFiyatlar() {
		Stream<Arguments> sinirlar = Stream.of(
				Arguments.of(1, new BigDecimal("0.00")),
				Arguments.of(1, new BigDecimal("0.01")),
				Arguments.of(IsEmri.KALEM_ADEDI_UST_SINIRI, new BigDecimal("9999999999.99")));
		Stream<Arguments> rastgeleler = Stream.generate(() -> Arguments.of(rastgeleAdet(), rastgeleTutar()))
				.limit(RASTGELE_DENEME_SAYISI);
		return Stream.concat(sinirlar, rastgeleler);
	}

	@Test
	void yeniIsEmriAcikDurumdaVeKalemsizdir() {
		IsEmri isEmri = new IsEmri(7L, "Fren bakımı", new BigDecimal("150"));

		assertThat(isEmri.getDurum()).isEqualTo(IsEmriDurumu.ACIK);
		assertThat(isEmri.getAracId()).isEqualTo(7L);
		assertThat(isEmri.getKalemler()).isEmpty();
		assertThat(isEmri.parcaTutari()).isEqualByComparingTo("0");
		assertThat(isEmri.getKapanisZamani()).isNull();
	}

	@Test
	void aciklamaKirpilirVeIscilikIkiOndalikliSaklanir() {
		IsEmri isEmri = new IsEmri(1L, "  Yağ değişimi  ", new BigDecimal("150.5"));

		assertThat(isEmri.getAciklama()).isEqualTo("Yağ değişimi");
		assertThat(isEmri.getIscilikUcreti()).isEqualByComparingTo("150.50");
		assertThat(isEmri.getIscilikUcreti().scale()).isEqualTo(2);
	}

	@Test
	void bosDegerlerNullPointerFirlatir() {
		assertThatThrownBy(() -> new IsEmri(null, "x", BigDecimal.ONE))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("Araç");
		assertThatThrownBy(() -> new IsEmri(1L, null, BigDecimal.ONE))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("açıklama");
		assertThatThrownBy(() -> new IsEmri(1L, "x", null))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("İşçilik");
	}

	@ParameterizedTest(name = "aciklama=''{0}''")
	@ValueSource(strings = { "", " ", "   ", "\t\n" })
	void bosAciklamaReddedilir(String aciklama) {
		assertThatThrownBy(() -> new IsEmri(1L, aciklama, BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("açıklaması");
	}

	@Test
	void aciklamaUzunluguSinirdaKabulEdilirAsildigindaReddedilir() {
		assertThat(new IsEmri(1L, "a".repeat(500), BigDecimal.ONE).getAciklama()).hasSize(500);
		assertThatThrownBy(() -> new IsEmri(1L, "a".repeat(501), BigDecimal.ONE))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("500");
	}

	@ParameterizedTest(name = "iscilik={0}")
	@ValueSource(strings = { "-0.01", "-1", "10.005", "0.001", "12345678901", "99999999999.99" })
	void gecersizIscilikUcretiReddedilir(String ucret) {
		assertThatThrownBy(() -> new IsEmri(1L, "x", new BigDecimal(ucret)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@ParameterizedTest(name = "iscilik={0}")
	@ValueSource(strings = { "0", "0.00", "10.500", "9999999999.99", "100" })
	void gecerliIscilikUcretiKabulEdilir(String ucret) {
		IsEmri isEmri = new IsEmri(1L, "x", new BigDecimal(ucret));

		assertThat(isEmri.getIscilikUcreti()).isEqualByComparingTo(ucret);
		assertThat(isEmri.getIscilikUcreti().scale()).isEqualTo(2);
	}

	@ParameterizedTest(name = "adet={0}, fiyat={1}")
	@MethodSource("adetVeFiyatlar")
	void kalemEklenirVeTutarAdetCarpiFiyatKadarOlur(int adet, BigDecimal fiyat) {
		IsEmri isEmri = acikIsEmri();
		long parcaId = rastgeleId();

		isEmri.kalemEkle(parcaId, adet, fiyat);

		assertThat(isEmri.getKalemler()).hasSize(1);
		IsEmriKalem kalem = isEmri.getKalemler().get(0);
		assertThat(kalem.getParcaId()).isEqualTo(parcaId);
		assertThat(kalem.getAdet()).isEqualTo(adet);
		assertThat(kalem.getBirimFiyat()).isEqualByComparingTo(fiyat);
		assertThat(isEmri.parcaTutari()).isEqualByComparingTo(fiyat.multiply(BigDecimal.valueOf(adet)));
	}

	@Test
	void ayniParcaIkinciKezEklenirseAdetlerToplanirVeFiyatIlkEklenenKalir() {
		IsEmri isEmri = acikIsEmri();

		isEmri.kalemEkle(5L, 3, new BigDecimal("10.00"));
		isEmri.kalemEkle(5L, 4, new BigDecimal("99.00"));

		assertThat(isEmri.getKalemler()).hasSize(1);
		assertThat(isEmri.getKalemler().get(0).getAdet()).isEqualTo(7);
		assertThat(isEmri.parcaTutari()).isEqualByComparingTo("70.00");
	}

	@Test
	void farkliParcalarAyriKalemOlurVeTutarlarToplanir() {
		IsEmri isEmri = acikIsEmri();

		isEmri.kalemEkle(1L, 2, new BigDecimal("10.50"));
		isEmri.kalemEkle(2L, 3, new BigDecimal("0.10"));

		assertThat(isEmri.getKalemler()).hasSize(2);
		assertThat(isEmri.parcaTutari()).isEqualByComparingTo("21.30");
	}

	@ParameterizedTest(name = "adet={0}")
	@ValueSource(ints = { 0, -1, Integer.MIN_VALUE, IsEmri.KALEM_ADEDI_UST_SINIRI + 1, Integer.MAX_VALUE })
	void gecersizAdetReddedilirVeKalemEklenmez(int adet) {
		IsEmri isEmri = acikIsEmri();

		assertThatThrownBy(() -> isEmri.kalemEkle(1L, adet, BigDecimal.TEN))
				.isInstanceOf(IllegalArgumentException.class);
		assertThat(isEmri.getKalemler()).isEmpty();
	}

	@Test
	void birlesenAdetUstSiniriAsarsaReddedilirVeMevcutAdetDegismez() {
		IsEmri isEmri = acikIsEmri();
		isEmri.kalemEkle(1L, IsEmri.KALEM_ADEDI_UST_SINIRI, BigDecimal.TEN);

		assertThatThrownBy(() -> isEmri.kalemEkle(1L, 1, BigDecimal.TEN))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining(String.valueOf(IsEmri.KALEM_ADEDI_UST_SINIRI));
		assertThat(isEmri.getKalemler().get(0).getAdet()).isEqualTo(IsEmri.KALEM_ADEDI_UST_SINIRI);
	}

	@ParameterizedTest(name = "fiyat={0}")
	@ValueSource(strings = { "-0.01", "10.005", "12345678901" })
	void gecersizKalemFiyatiReddedilir(String fiyat) {
		IsEmri isEmri = acikIsEmri();

		assertThatThrownBy(() -> isEmri.kalemEkle(1L, 1, new BigDecimal(fiyat)))
				.isInstanceOf(IllegalArgumentException.class);
		assertThat(isEmri.getKalemler()).isEmpty();
	}

	@Test
	void bosParcaNumarasiVeFiyatNullPointerFirlatir() {
		IsEmri isEmri = acikIsEmri();

		assertThatThrownBy(() -> isEmri.kalemEkle(null, 1, BigDecimal.TEN))
				.isInstanceOf(NullPointerException.class);
		assertThatThrownBy(() -> isEmri.kalemEkle(1L, 1, null)).isInstanceOf(NullPointerException.class);
	}

	@ParameterizedTest(name = "durum={0}")
	@ValueSource(strings = { "KAPANDI", "IPTAL" })
	void acikOlmayanIsEmrineParcaEklenemez(String durum) {
		IsEmri isEmri = acikIsEmri();
		isEmri.kalemEkle(1L, 1, BigDecimal.TEN);
		ReflectionTestUtils.setField(isEmri, "durum", IsEmriDurumu.valueOf(durum));

		assertThatThrownBy(() -> isEmri.kalemEkle(2L, 1, BigDecimal.TEN))
				.isInstanceOf(IsEmriDurumuUygunDegilException.class)
				.hasMessageContaining(durum);
		assertThat(isEmri.getKalemler()).hasSize(1);
	}

	@Test
	void acikIsEmriKapatilirDurumVeKapanisZamaniYazilir() {
		IsEmri isEmri = acikIsEmri();
		OffsetDateTime zaman = OffsetDateTime.parse("2026-11-27T10:15:30+03:00");

		isEmri.kapat(zaman);

		assertThat(isEmri.getDurum()).isEqualTo(IsEmriDurumu.KAPANDI);
		assertThat(isEmri.getKapanisZamani()).isEqualTo(zaman);
	}

	@Test
	void kapananIsEmrineParcaEklenemez() {
		IsEmri isEmri = acikIsEmri();
		isEmri.kapat(OffsetDateTime.now());

		assertThatThrownBy(() -> isEmri.kalemEkle(1L, 1, BigDecimal.TEN))
				.isInstanceOf(IsEmriDurumuUygunDegilException.class)
				.hasMessageContaining("KAPANDI");
		assertThat(isEmri.getKalemler()).isEmpty();
	}

	@ParameterizedTest(name = "durum={0}")
	@ValueSource(strings = { "KAPANDI", "IPTAL" })
	void acikOlmayanIsEmriKapatilamazVeDurumuDegismez(String durum) {
		IsEmri isEmri = acikIsEmri();
		ReflectionTestUtils.setField(isEmri, "durum", IsEmriDurumu.valueOf(durum));

		assertThatThrownBy(() -> isEmri.kapat(OffsetDateTime.now()))
				.isInstanceOf(IsEmriDurumuUygunDegilException.class)
				.hasMessageContaining(durum);
		assertThat(isEmri.getDurum()).isEqualTo(IsEmriDurumu.valueOf(durum));
		assertThat(isEmri.getKapanisZamani()).isNull();
	}

	@Test
	void ikinciKezKapatmaIlkKapanisZamaniniKorur() {
		IsEmri isEmri = acikIsEmri();
		OffsetDateTime ilk = OffsetDateTime.parse("2026-11-27T10:00:00+03:00");
		isEmri.kapat(ilk);

		assertThatThrownBy(() -> isEmri.kapat(ilk.plusHours(5))).isInstanceOf(IsEmriDurumuUygunDegilException.class);
		assertThat(isEmri.getKapanisZamani()).isEqualTo(ilk);
	}

	@Test
	void bosKapanisZamaniNullPointerFirlatirVeIsEmriAcikKalir() {
		IsEmri isEmri = acikIsEmri();

		assertThatThrownBy(() -> isEmri.kapat(null)).isInstanceOf(NullPointerException.class);
		assertThat(isEmri.getDurum()).isEqualTo(IsEmriDurumu.ACIK);
	}

	@Test
	void kalemListesiDisaridanDegistirilemez() {
		IsEmri isEmri = acikIsEmri();
		isEmri.kalemEkle(1L, 1, BigDecimal.TEN);

		assertThatThrownBy(() -> isEmri.getKalemler().clear()).isInstanceOf(UnsupportedOperationException.class);
	}

}
