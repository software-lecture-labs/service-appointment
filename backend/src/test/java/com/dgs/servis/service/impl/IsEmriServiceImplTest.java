package com.dgs.servis.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.IsEmriDurumu;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.exception.IsEmriDurumuUygunDegilException;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.mapper.IsEmriMapper;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.IsEmriRepository;
import com.dgs.servis.repository.ParcaRepository;

/**
 * Servis, Spring ve veritabanı olmadan test edilir: bağımlılıklar constructor ile verildiği için
 * repository'ler sahte nesneyle değiştirilebilir.
 */
@ExtendWith(MockitoExtension.class)
class IsEmriServiceImplTest {

	private static final long ISEMRI_ID = 1L;
	private static final long PARCA_ID = 5L;

	@Mock
	private IsEmriRepository isEmriRepository;

	@Mock
	private AracRepository aracRepository;

	@Mock
	private ParcaRepository parcaRepository;

	private IsEmriServiceImpl servis;

	@BeforeEach
	void kur() {
		servis = new IsEmriServiceImpl(isEmriRepository, aracRepository, parcaRepository, new IsEmriMapper());
	}

	private static Parca parca(int stok, String fiyat) {
		Parca parca = new Parca("P-" + PARCA_ID, "Filtre", stok, new BigDecimal(fiyat));
		ReflectionTestUtils.setField(parca, "id", PARCA_ID);
		return parca;
	}

	private static IsEmri acikIsEmri() {
		return new IsEmri(7L, "Periyodik bakım", new BigDecimal("100.00"));
	}

	/** Sınır değerler + her çalışmada yeniden üretilen rastgele (adet, fiyat) çiftleri. */
	static Stream<Arguments> adetVeFiyatlar() {
		Stream<Arguments> sinirlar = Stream.of(
				Arguments.of(1, "0.00"),
				Arguments.of(1, "0.01"),
				Arguments.of(IsEmri.KALEM_ADEDI_UST_SINIRI, "9999999999.99"));
		Stream<Arguments> rastgeleler = Stream.generate(() -> Arguments.of(
				ThreadLocalRandom.current().nextInt(1, 1_000),
				BigDecimal.valueOf(ThreadLocalRandom.current().nextLong(0, 10_000_000), 2).toPlainString()))
				.limit(15);
		return Stream.concat(sinirlar, rastgeleler);
	}

	@Test
	void olustur_araciVarsaAcikIsEmriKaydeder() {
		when(aracRepository.existsById(7L)).thenReturn(true);
		when(isEmriRepository.save(any(IsEmri.class))).thenAnswer(cagri -> cagri.getArgument(0));

		IsEmriYaniti yanit = servis.olustur(new IsEmriOlusturIstegi(7L, " Fren bakımı ", new BigDecimal("150")));

		assertThat(yanit.aracId()).isEqualTo(7L);
		assertThat(yanit.aciklama()).isEqualTo("Fren bakımı");
		assertThat(yanit.durum()).isEqualTo(IsEmriDurumu.ACIK);
		assertThat(yanit.iscilikUcreti()).isEqualByComparingTo("150.00");
		assertThat(yanit.kalemler()).isEmpty();
		assertThat(yanit.parcaTutari()).isEqualByComparingTo("0");
	}

	@Test
	void olustur_olmayanAracIcinKayitBulunamadiFirlatirVeKaydetmez() {
		when(aracRepository.existsById(99L)).thenReturn(false);

		assertThatThrownBy(() -> servis.olustur(new IsEmriOlusturIstegi(99L, "x", BigDecimal.ONE)))
				.isInstanceOf(KayitBulunamadiException.class)
				.hasMessageContaining("99");
		verify(isEmriRepository, never()).save(any());
	}

	@Test
	void getir_kayitYoksaKayitBulunamadiFirlatir() {
		when(isEmriRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servis.getir(99L))
				.isInstanceOf(KayitBulunamadiException.class)
				.hasMessageContaining("99");
	}

	@Test
	void getir_kalemleriVeTutariYanitaYansitir() {
		IsEmri isEmri = acikIsEmri();
		isEmri.kalemEkle(PARCA_ID, 2, new BigDecimal("10.50"));
		when(isEmriRepository.findById(ISEMRI_ID)).thenReturn(Optional.of(isEmri));

		IsEmriYaniti yanit = servis.getir(ISEMRI_ID);

		assertThat(yanit.kalemler()).hasSize(1);
		assertThat(yanit.kalemler().get(0).tutar()).isEqualByComparingTo("21.00");
		assertThat(yanit.parcaTutari()).isEqualByComparingTo("21.00");
	}

	@ParameterizedTest(name = "adet={0}, fiyat={1}")
	@MethodSource("adetVeFiyatlar")
	void parcaEkle_parcaninGuncelFiyatiniKalemeKopyalarVeStokaDokunmaz(int adet, String fiyat) {
		Parca parca = parca(10, fiyat);
		IsEmri isEmri = acikIsEmri();
		when(isEmriRepository.kilitleyerekGetir(ISEMRI_ID)).thenReturn(Optional.of(isEmri));
		when(parcaRepository.findById(PARCA_ID)).thenReturn(Optional.of(parca));

		IsEmriYaniti yanit = servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(PARCA_ID, adet));

		assertThat(yanit.kalemler()).hasSize(1);
		assertThat(yanit.kalemler().get(0).adet()).isEqualTo(adet);
		assertThat(yanit.kalemler().get(0).birimFiyat()).isEqualByComparingTo(fiyat);
		assertThat(yanit.parcaTutari()).isEqualByComparingTo(new BigDecimal(fiyat).multiply(BigDecimal.valueOf(adet)));
		assertThat(parca.getStokAdedi()).isEqualTo(10);
	}

	/** Stok yalnızca iş emri kapanırken kontrol edilir; eklerken yetersiz stok hata sebebi değildir. */
	@Test
	void parcaEkle_stokYetersizOlsaBileKalemEklenir() {
		Parca parca = parca(2, "10.00");
		IsEmri isEmri = acikIsEmri();
		when(isEmriRepository.kilitleyerekGetir(ISEMRI_ID)).thenReturn(Optional.of(isEmri));
		when(parcaRepository.findById(PARCA_ID)).thenReturn(Optional.of(parca));

		IsEmriYaniti yanit = servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(PARCA_ID, 50));

		assertThat(yanit.kalemler().get(0).adet()).isEqualTo(50);
		assertThat(parca.getStokAdedi()).isEqualTo(2);
	}

	@Test
	void parcaEkle_ayniParcaIkinciKezEklenirseAdetlerToplanir() {
		Parca parca = parca(10, "10.00");
		IsEmri isEmri = acikIsEmri();
		when(isEmriRepository.kilitleyerekGetir(ISEMRI_ID)).thenReturn(Optional.of(isEmri));
		when(parcaRepository.findById(PARCA_ID)).thenReturn(Optional.of(parca));

		servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(PARCA_ID, 2));
		IsEmriYaniti yanit = servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(PARCA_ID, 3));

		assertThat(yanit.kalemler()).hasSize(1);
		assertThat(yanit.kalemler().get(0).adet()).isEqualTo(5);
	}

	@Test
	void parcaEkle_olmayanIsEmriIcinKayitBulunamadiFirlatirVeParcayaBakmaz() {
		when(isEmriRepository.kilitleyerekGetir(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servis.parcaEkle(99L, new KalemEkleIstegi(PARCA_ID, 1)))
				.isInstanceOf(KayitBulunamadiException.class)
				.hasMessageContaining("99");
		verify(parcaRepository, never()).findById(any());
	}

	@Test
	void parcaEkle_olmayanParcaIcinKayitBulunamadiFirlatirVeKalemEklemez() {
		IsEmri isEmri = acikIsEmri();
		when(isEmriRepository.kilitleyerekGetir(ISEMRI_ID)).thenReturn(Optional.of(isEmri));
		when(parcaRepository.findById(404L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(404L, 1)))
				.isInstanceOf(KayitBulunamadiException.class)
				.hasMessageContaining("404");
		assertThat(isEmri.getKalemler()).isEmpty();
	}

	@ParameterizedTest(name = "durum={0}")
	@ValueSource(strings = { "KAPANDI", "IPTAL" })
	void parcaEkle_acikOlmayanIsEmrineEklemeyiReddeder(String durum) {
		IsEmri isEmri = acikIsEmri();
		ReflectionTestUtils.setField(isEmri, "durum", IsEmriDurumu.valueOf(durum));
		when(isEmriRepository.kilitleyerekGetir(ISEMRI_ID)).thenReturn(Optional.of(isEmri));
		when(parcaRepository.findById(PARCA_ID)).thenReturn(Optional.of(parca(10, "10.00")));

		assertThatThrownBy(() -> servis.parcaEkle(ISEMRI_ID, new KalemEkleIstegi(PARCA_ID, 1)))
				.isInstanceOf(IsEmriDurumuUygunDegilException.class)
				.hasMessageContaining(durum);
		assertThat(isEmri.getKalemler()).isEmpty();
	}

}
