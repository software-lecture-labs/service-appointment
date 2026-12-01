package com.dgs.servis.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.dgs.servis.TestcontainersConfiguration;
import com.dgs.servis.entity.Fatura;

/**
 * Fatura entity'si ile Flyway şemasının gerçek PostgreSQL üzerinde birlikte doğru çalıştığını doğrular:
 * saklama, geniş tutar kolonları, bir iş emrine tek fatura kuralı ve V301 CHECK kısıtları.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class FaturaRepositoryTest {

	private static final String HAM_FATURA = "INSERT INTO fatura (is_emri_id, fatura_no, parca_tutari, iscilik_tutari, "
			+ "toplam_tutar, kesim_zamani) VALUES (?, ?, ?, ?, ?, now())";

	@Autowired
	private FaturaRepository faturaRepository;

	@Autowired
	private TestEntityManager em;

	@Autowired
	private JdbcTemplate jdbc;

	private long isEmriEkle() {
		return jdbc.queryForObject(
				"INSERT INTO is_emri (arac_id, aciklama, durum, iscilik_ucreti) VALUES (1, 'x', 'ACIK', 0) RETURNING id",
				Long.class);
	}

	@Test
	void faturaKaydedilirVeAyniOkunur() {
		long isEmriId = isEmriEkle();
		Fatura kayitli = faturaRepository.saveAndFlush(new Fatura(isEmriId, "F-2026-000001",
				new BigDecimal("599.90"), new BigDecimal("500.5"), OffsetDateTime.parse("2026-11-27T10:15:30+03:00")));
		em.clear();

		Fatura okunan = faturaRepository.findByIsEmriId(isEmriId).orElseThrow();

		assertThat(okunan.getId()).isEqualTo(kayitli.getId());
		assertThat(okunan.getFaturaNo()).isEqualTo("F-2026-000001");
		assertThat(okunan.getParcaTutari()).isEqualByComparingTo("599.90");
		assertThat(okunan.getIscilikTutari()).isEqualByComparingTo("500.50");
		assertThat(okunan.getToplamTutar()).isEqualByComparingTo("1100.40");
		assertThat(okunan.getKesimZamani().toInstant()).isEqualTo(OffsetDateTime.parse("2026-11-27T10:15:30+03:00").toInstant());
	}

	@Test
	void enBuyukKalemTutariKolonaSigarVeTasmaz() {
		long isEmriId = isEmriEkle();
		BigDecimal buyuk = new BigDecimal("9999999999999999999999999999.99");
		faturaRepository.saveAndFlush(
				new Fatura(isEmriId, "F-BUYUK-1", buyuk, BigDecimal.ZERO, OffsetDateTime.now()));
		em.clear();

		assertThat(faturaRepository.findByIsEmriId(isEmriId).orElseThrow().getToplamTutar())
				.isEqualByComparingTo(buyuk);
	}

	@Test
	void sonrakiFaturaSayisiHerCagridaArtar() {
		long ilk = faturaRepository.sonrakiFaturaSayisi();
		long ikinci = faturaRepository.sonrakiFaturaSayisi();

		assertThat(ikinci).isGreaterThan(ilk);
	}

	@Test
	void veritabani_ayniIsEmriIcinIkinciFaturayiReddeder() {
		long isEmriId = isEmriEkle();
		jdbc.update(HAM_FATURA, isEmriId, "F-A-1", 10, 5, 15);

		assertThatThrownBy(() -> jdbc.update(HAM_FATURA, isEmriId, "F-A-2", 10, 5, 15))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("uk_fatura_is_emri");
	}

	@Test
	void veritabani_ayniFaturaNumarasiniIkinciKezReddeder() {
		long birinci = isEmriEkle();
		long ikinci = isEmriEkle();
		jdbc.update(HAM_FATURA, birinci, "F-AYNI", 10, 5, 15);

		assertThatThrownBy(() -> jdbc.update(HAM_FATURA, ikinci, "F-AYNI", 10, 5, 15))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("uk_fatura_no");
	}

	@Test
	void veritabani_tutarsizToplamiEntityDisindanYazilsaBileReddeder() {
		long isEmriId = isEmriEkle();

		assertThatThrownBy(() -> jdbc.update(HAM_FATURA, isEmriId, "F-T-1", 10, 5, 99))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_fatura_toplam");
	}

	@Test
	void veritabani_negatifTutariReddeder() {
		long isEmriId = isEmriEkle();

		assertThatThrownBy(() -> jdbc.update(HAM_FATURA, isEmriId, "F-N-1", -10, 15, 5))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_fatura_tutarlar");
	}

	@Test
	void veritabani_olmayanIsEmriyeBagliFaturayiReddeder() {
		assertThatThrownBy(() -> jdbc.update(HAM_FATURA, 999_999L, "F-O-1", 10, 5, 15))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void veritabani_tutarliFaturayiKabulEder() {
		long isEmriId = isEmriEkle();

		assertThatCode(() -> jdbc.update(HAM_FATURA, isEmriId, "F-OK-1", 10, 5, 15)).doesNotThrowAnyException();
	}

}
