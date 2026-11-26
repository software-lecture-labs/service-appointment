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

/**
 * Fatura kuralları belirli örnek değerlere değil, her geçerli değere uyması gereken genel kurallardır;
 * testler sınır değerlerle birlikte her çalışmada yeniden üretilen rastgele değerlerle çalışır.
 */
class FaturaTest {

	private static final OffsetDateTime ZAMAN = OffsetDateTime.parse("2026-11-27T10:15:30+03:00");

	private static BigDecimal rastgeleTutar() {
		return BigDecimal.valueOf(ThreadLocalRandom.current().nextLong(0, 100_000_000_000L), 2);
	}

	/** Sınır değerler + rastgele (parça tutarı, işçilik tutarı) çiftleri. */
	static Stream<Arguments> tutarCiftleri() {
		Stream<Arguments> sinirlar = Stream.of(
				Arguments.of(new BigDecimal("0.00"), new BigDecimal("0.00")),
				Arguments.of(new BigDecimal("0.01"), new BigDecimal("0.01")),
				Arguments.of(new BigDecimal("9999999999999999.99"), new BigDecimal("9999999999.99")));
		Stream<Arguments> rastgeleler = Stream.generate(() -> Arguments.of(rastgeleTutar(), rastgeleTutar()))
				.limit(20);
		return Stream.concat(sinirlar, rastgeleler);
	}

	@ParameterizedTest(name = "parca={0}, iscilik={1}")
	@MethodSource("tutarCiftleri")
	void toplamTutarParcaVeIscilikToplamiOlarakHesaplanir(BigDecimal parca, BigDecimal iscilik) {
		Fatura fatura = new Fatura(1L, "F-2026-000001", parca, iscilik, ZAMAN);

		assertThat(fatura.getToplamTutar()).isEqualByComparingTo(parca.add(iscilik));
		assertThat(fatura.getToplamTutar().scale()).isEqualTo(2);
		assertThat(fatura.getParcaTutari()).isEqualByComparingTo(parca);
		assertThat(fatura.getIscilikTutari()).isEqualByComparingTo(iscilik);
		assertThat(fatura.getKesimZamani()).isEqualTo(ZAMAN);
	}

	@Test
	void faturaNoKirpilirVeAlanlarSaklanir() {
		Fatura fatura = new Fatura(7L, "  F-2026-000042  ", BigDecimal.TEN, BigDecimal.ONE, ZAMAN);

		assertThat(fatura.getFaturaNo()).isEqualTo("F-2026-000042");
		assertThat(fatura.getIsEmriId()).isEqualTo(7L);
	}

	@Test
	void bosDegerlerNullPointerFirlatir() {
		assertThatThrownBy(() -> new Fatura(null, "F-1", BigDecimal.ONE, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("İş emri");
		assertThatThrownBy(() -> new Fatura(1L, null, BigDecimal.ONE, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("Fatura numarası");
		assertThatThrownBy(() -> new Fatura(1L, "F-1", null, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("Parça tutarı");
		assertThatThrownBy(() -> new Fatura(1L, "F-1", BigDecimal.ONE, null, ZAMAN))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("İşçilik tutarı");
		assertThatThrownBy(() -> new Fatura(1L, "F-1", BigDecimal.ONE, BigDecimal.ONE, null))
				.isInstanceOf(NullPointerException.class).hasMessageContaining("Kesim zamanı");
	}

	@ParameterizedTest(name = "faturaNo=''{0}''")
	@ValueSource(strings = { "", " ", "   ", "\t" })
	void bosFaturaNoReddedilir(String faturaNo) {
		assertThatThrownBy(() -> new Fatura(1L, faturaNo, BigDecimal.ONE, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Fatura numarası");
	}

	@Test
	void faturaNoUzunluguSinirdaKabulEdilirAsildigindaReddedilir() {
		assertThat(new Fatura(1L, "F".repeat(20), BigDecimal.ONE, BigDecimal.ONE, ZAMAN).getFaturaNo()).hasSize(20);
		assertThatThrownBy(() -> new Fatura(1L, "F".repeat(21), BigDecimal.ONE, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("20");
	}

	@ParameterizedTest(name = "tutar={0}")
	@ValueSource(strings = { "-0.01", "-1", "10.005", "0.001" })
	void gecersizTutarlarReddedilir(String tutar) {
		assertThatThrownBy(() -> new Fatura(1L, "F-1", new BigDecimal(tutar), BigDecimal.ONE, ZAMAN))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new Fatura(1L, "F-1", BigDecimal.ONE, new BigDecimal(tutar), ZAMAN))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void toplamKolonunTamKismiAsarsaAnlasilirHataVerir() {
		BigDecimal enBuyuk = new BigDecimal("9999999999999999999999999999.99");

		assertThatThrownBy(() -> new Fatura(1L, "F-1", enBuyuk, BigDecimal.ONE, ZAMAN))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Toplam tutar");
		assertThat(new Fatura(1L, "F-1", enBuyuk, BigDecimal.ZERO, ZAMAN).getToplamTutar())
				.isEqualByComparingTo(enBuyuk);
	}

}
