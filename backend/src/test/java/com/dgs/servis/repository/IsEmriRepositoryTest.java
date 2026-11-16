package com.dgs.servis.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.dgs.servis.TestcontainersConfiguration;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.IsEmriDurumu;
import com.dgs.servis.entity.Parca;

/**
 * İş emri entity'leri ile Flyway şemasının gerçek PostgreSQL üzerinde birlikte doğru çalıştığını doğrular:
 * saklama, kalem birleştirme, fiyat kopyası ve veritabanı kuralları (V102).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class IsEmriRepositoryTest {

	private static final String HAM_IS_EMRI = "INSERT INTO is_emri (arac_id, aciklama, durum, iscilik_ucreti, kapanis_zamani) "
			+ "VALUES (1, ?, ?, ?, %s)";

	@Autowired
	private IsEmriRepository isEmriRepository;

	@Autowired
	private ParcaRepository parcaRepository;

	@Autowired
	private TestEntityManager em;

	@Autowired
	private JdbcTemplate jdbc;

	private Parca parcaKaydet(String kod, String fiyat) {
		return parcaRepository.saveAndFlush(new Parca(kod, "Parça " + kod, 10, new BigDecimal(fiyat)));
	}

	private long hamIsEmriEkle() {
		return jdbc.queryForObject(
				"INSERT INTO is_emri (arac_id, aciklama, durum, iscilik_ucreti) VALUES (1, 'x', 'ACIK', 0) RETURNING id",
				Long.class);
	}

	@Test
	void isEmriKalemleriyleBirlikteKaydedilirVeAyniOkunur() {
		Parca yag = parcaKaydet("YAG-1", "250.00");
		Parca filtre = parcaKaydet("FLT-1", "99.90");
		IsEmri isEmri = new IsEmri(42L, "Periyodik bakım", new BigDecimal("500.5"));
		isEmri.kalemEkle(yag.getId(), 2, yag.getBirimFiyat());
		isEmri.kalemEkle(filtre.getId(), 1, filtre.getBirimFiyat());
		isEmriRepository.saveAndFlush(isEmri);
		em.clear();

		IsEmri okunan = isEmriRepository.findById(isEmri.getId()).orElseThrow();

		assertThat(okunan.getDurum()).isEqualTo(IsEmriDurumu.ACIK);
		assertThat(okunan.getAracId()).isEqualTo(42L);
		assertThat(okunan.getIscilikUcreti()).isEqualByComparingTo("500.50");
		assertThat(okunan.getAcilisZamani()).isNotNull();
		assertThat(okunan.getKapanisZamani()).isNull();
		assertThat(okunan.getKalemler()).hasSize(2);
		assertThat(okunan.parcaTutari()).isEqualByComparingTo("599.90");
	}

	@Test
	void kalemdeSaklananFiyatParcaFiyatiSonradanDegisseDeDegismez() {
		Parca parca = parcaKaydet("YAG-1", "250.00");
		IsEmri isEmri = new IsEmri(1L, "Yağ değişimi", BigDecimal.ZERO);
		isEmri.kalemEkle(parca.getId(), 2, parca.getBirimFiyat());
		isEmriRepository.saveAndFlush(isEmri);

		parca.bilgileriGuncelle(parca.getAd(), new BigDecimal("999.00"));
		parcaRepository.saveAndFlush(parca);
		em.clear();

		IsEmri okunan = isEmriRepository.findById(isEmri.getId()).orElseThrow();
		assertThat(okunan.parcaTutari()).isEqualByComparingTo("500.00");
	}

	@Test
	void ayniParcaIkinciKezEklenirseTekSatirdaBirlesirVeKaydedilir() {
		Parca parca = parcaKaydet("YAG-1", "10.00");
		IsEmri isEmri = new IsEmri(1L, "x", BigDecimal.ZERO);
		isEmri.kalemEkle(parca.getId(), 2, parca.getBirimFiyat());
		isEmriRepository.saveAndFlush(isEmri);
		em.clear();

		IsEmri okunan = isEmriRepository.findById(isEmri.getId()).orElseThrow();
		okunan.kalemEkle(parca.getId(), 3, parca.getBirimFiyat());
		isEmriRepository.saveAndFlush(okunan);
		em.clear();

		IsEmri yeniden = isEmriRepository.findById(isEmri.getId()).orElseThrow();
		assertThat(yeniden.getKalemler()).hasSize(1);
		assertThat(yeniden.getKalemler().get(0).getAdet()).isEqualTo(5);
	}

	@Test
	void isEmriSilinirseKalemleriDeSilinirAmaParcaKalir() {
		Parca parca = parcaKaydet("YAG-1", "10.00");
		IsEmri isEmri = new IsEmri(1L, "x", BigDecimal.ZERO);
		isEmri.kalemEkle(parca.getId(), 1, parca.getBirimFiyat());
		isEmriRepository.saveAndFlush(isEmri);

		isEmriRepository.delete(isEmri);
		isEmriRepository.flush();

		assertThat(jdbc.queryForObject("SELECT count(*) FROM is_emri_kalem", Long.class)).isZero();
		assertThat(parcaRepository.findById(parca.getId())).isPresent();
	}

	@Test
	void kalemiOlanParcaSilinemez() {
		Parca parca = parcaKaydet("YAG-1", "10.00");
		IsEmri isEmri = new IsEmri(1L, "x", BigDecimal.ZERO);
		isEmri.kalemEkle(parca.getId(), 1, parca.getBirimFiyat());
		isEmriRepository.saveAndFlush(isEmri);

		assertThatThrownBy(() -> {
			parcaRepository.delete(parca);
			parcaRepository.flush();
		}).isInstanceOf(DataIntegrityViolationException.class);
	}

	@ParameterizedTest(name = "aciklama=''{0}''")
	@ValueSource(strings = { "", " ", "   " })
	void veritabani_bosAciklamayiEntityDisindanYazilsaBileReddeder(String aciklama) {
		assertThatThrownBy(() -> jdbc.update(HAM_IS_EMRI.formatted("NULL"), aciklama, "ACIK", 0))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_is_emri_aciklama");
	}

	@Test
	void veritabani_taniminDisindakiDurumuReddeder() {
		assertThatThrownBy(() -> jdbc.update(HAM_IS_EMRI.formatted("NULL"), "x", "BEKLEMEDE", 0))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_is_emri_durum");
	}

	@Test
	void veritabani_negatifIscilikUcretiniReddeder() {
		assertThatThrownBy(() -> jdbc.update(HAM_IS_EMRI.formatted("NULL"), "x", "ACIK", -1))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_is_emri_iscilik_ucreti");
	}

	@ParameterizedTest(name = "durum={0}, kapanis={1}")
	@CsvSource({ "ACIK, NULL", "KAPANDI, now()", "IPTAL, now()" })
	void veritabani_durumlaTutarliKapanisZamaniniKabulEder(String durum, String kapanis) {
		assertThatCode(() -> jdbc.update(HAM_IS_EMRI.formatted(kapanis), "x", durum, 0)).doesNotThrowAnyException();
	}

	/** Her satır ayrı testtir: PostgreSQL hata veren bir işlemin kalanını iptal eder. */
	@ParameterizedTest(name = "durum={0}, kapanis={1}")
	@CsvSource({ "ACIK, now()", "KAPANDI, NULL", "IPTAL, NULL" })
	void veritabani_durumlaTutarsizKapanisZamaniniReddeder(String durum, String kapanis) {
		assertThatThrownBy(() -> jdbc.update(HAM_IS_EMRI.formatted(kapanis), "x", durum, 0))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_is_emri_kapanis");
	}

	@ParameterizedTest(name = "adet={0}")
	@ValueSource(ints = { 0, -1 })
	void veritabani_sifirVeyaNegatifKalemAdediniReddeder(int adet) {
		Parca parca = parcaKaydet("YAG-1", "10.00");
		long isEmriId = hamIsEmriEkle();

		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO is_emri_kalem (is_emri_id, parca_id, adet, birim_fiyat) VALUES (?, ?, ?, 1)",
				isEmriId, parca.getId(), adet))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("ck_is_emri_kalem_adet");
	}

	@Test
	void veritabani_ayniParcayiAyniIsEmrineIkiSatirOlarakEklemeyiReddeder() {
		Parca parca = parcaKaydet("YAG-1", "10.00");
		long isEmriId = hamIsEmriEkle();
		String ekle = "INSERT INTO is_emri_kalem (is_emri_id, parca_id, adet, birim_fiyat) VALUES (?, ?, 1, 1)";
		jdbc.update(ekle, isEmriId, parca.getId());

		assertThatThrownBy(() -> jdbc.update(ekle, isEmriId, parca.getId()))
				.isInstanceOf(DataIntegrityViolationException.class)
				.hasMessageContaining("uk_is_emri_kalem_parca");
	}

	@Test
	void veritabani_olmayanParcayaBagliKalemiReddeder() {
		long isEmriId = hamIsEmriEkle();

		assertThatThrownBy(() -> jdbc.update(
				"INSERT INTO is_emri_kalem (is_emri_id, parca_id, adet, birim_fiyat) VALUES (?, 999999, 1, 1)", isEmriId))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

}
