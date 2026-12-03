package com.dgs.servis.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.dgs.servis.TestcontainersConfiguration;
import com.dgs.servis.entity.Arac;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.MusteriRepository;
import com.dgs.servis.repository.ParcaRepository;

/**
 * İş emri API'sini gerçek PostgreSQL (Testcontainers) ve Flyway şeması üzerinde uçtan uca test eder.
 *
 * <p>Sınıf {@code @Transactional}'dır: MockMvc isteği test ile aynı thread'de çalıştığı için servisin
 * transaction'ı testinkine katılır ve her test sonunda geri alınır, veritabanında test verisi kalmaz.
 * Bu yüzden "hata olunca hiçbir şey kalıcı olmaz" davranışı burada değil, servis düzeyindeki
 * transaction testlerinde sınanır; burada HTTP sözleşmesine (durum kodları, hata kodları, JSON) bakılır.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(TestcontainersConfiguration.class)
class IsEmriApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MusteriRepository musteriRepository;

	@Autowired
	private AracRepository aracRepository;

	@Autowired
	private ParcaRepository parcaRepository;

	private Long aracOlustur() {
		String benzersiz = UUID.randomUUID().toString();
		Musteri musteri = musteriRepository
				.save(new Musteri("Deniz", "Yılmaz", "05551234567", "musteri-" + benzersiz + "@example.com"));
		String plaka = "34 AB " + Math.abs(benzersiz.hashCode() % 9000 + 1000);
		return aracRepository.save(new Arac(plaka, "Volkswagen", "Golf", musteri)).getId();
	}

	private Long parcaOlustur(int stok, String birimFiyat) {
		String kod = "IE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		return parcaRepository.save(new Parca(kod, "Fren balatası", stok, new BigDecimal(birimFiyat))).getId();
	}

	private ResultActions isEmriAc(Long aracId, String iscilik) throws Exception {
		return mockMvc.perform(post("/api/is-emirleri")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"aracId": %d, "aciklama": "Fren bakımı", "iscilikUcreti": %s}
						""".formatted(aracId, iscilik)));
	}

	private ResultActions kalemEkle(Object isEmriId, Long parcaId, int adet) throws Exception {
		return mockMvc.perform(post("/api/is-emirleri/{id}/kalemler", isEmriId)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"parcaId": %d, "adet": %d}
						""".formatted(parcaId, adet)));
	}

	private String isEmriAcVeIdAl(String iscilik) throws Exception {
		String govde = isEmriAc(aracOlustur(), iscilik).andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(govde, "$.id").toString();
	}

	@Test
	void isEmriAcilirVeGetirilir() throws Exception {
		Long aracId = aracOlustur();

		String govde = isEmriAc(aracId, "300.00")
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.aracId").value(aracId))
				.andExpect(jsonPath("$.durum").value("ACIK"))
				.andExpect(jsonPath("$.kalemler", hasSize(0)))
				.andReturn().getResponse().getContentAsString();
		String id = JsonPath.read(govde, "$.id").toString();

		mockMvc.perform(get("/api/is-emirleri/{id}", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.aciklama").value("Fren bakımı"))
				.andExpect(jsonPath("$.iscilikUcreti").value(300.00));
	}

	@Test
	void olmayanAracIcinIsEmriAcilirsa404Doner() throws Exception {
		isEmriAc(999_999L, "300.00")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.kod").value("KAYIT_BULUNAMADI"));
	}

	@Test
	void gecersizIstek400VeAlanHatalariniDoner() throws Exception {
		mockMvc.perform(post("/api/is-emirleri")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"aracId": 1, "aciklama": "", "iscilikUcreti": -5}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.kod").value("DOGRULAMA_HATASI"))
				.andExpect(jsonPath("$.alanHatalari.aciklama").exists())
				.andExpect(jsonPath("$.alanHatalari.iscilikUcreti").exists());
	}

	@Test
	void olmayanIsEmri404Doner() throws Exception {
		mockMvc.perform(get("/api/is-emirleri/{id}", 999_999))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.kod").value("KAYIT_BULUNAMADI"))
				.andExpect(jsonPath("$.yol").value("/api/is-emirleri/999999"));
	}

	@Test
	void parcaEklenirVeStokDegismez() throws Exception {
		String id = isEmriAcVeIdAl("100.00");
		Long parcaId = parcaOlustur(5, "250.00");

		kalemEkle(id, parcaId, 2)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.kalemler", hasSize(1)))
				.andExpect(jsonPath("$.kalemler[0].parcaId").value(parcaId))
				.andExpect(jsonPath("$.kalemler[0].adet").value(2))
				.andExpect(jsonPath("$.parcaTutari").value(500.00));

		assertThat(parcaRepository.findById(parcaId).orElseThrow().getStokAdedi()).isEqualTo(5);
	}

	@Test
	void olmayanParcaEklenirse404Doner() throws Exception {
		String id = isEmriAcVeIdAl("100.00");

		kalemEkle(id, 999_999L, 1)
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.kod").value("KAYIT_BULUNAMADI"));
	}

	@Test
	void gecersizAdetIle400Doner() throws Exception {
		String id = isEmriAcVeIdAl("100.00");
		Long parcaId = parcaOlustur(5, "250.00");

		kalemEkle(id, parcaId, 0)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.alanHatalari.adet").exists());
	}

	@Test
	void kapatinca_stokDuserFaturaKesilirVeIsEmriKapanir() throws Exception {
		String id = isEmriAcVeIdAl("100.00");
		Long parcaId = parcaOlustur(5, "250.00");
		kalemEkle(id, parcaId, 2).andExpect(status().isOk());

		mockMvc.perform(post("/api/is-emirleri/{id}/kapat", id))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.isEmriId").value(Long.parseLong(id)))
				.andExpect(jsonPath("$.faturaNo").value(org.hamcrest.Matchers.startsWith("F-")))
				.andExpect(jsonPath("$.parcaTutari").value(500.00))
				.andExpect(jsonPath("$.iscilikTutari").value(100.00))
				.andExpect(jsonPath("$.toplamTutar").value(600.00));

		assertThat(parcaRepository.findById(parcaId).orElseThrow().getStokAdedi()).isEqualTo(3);
		mockMvc.perform(get("/api/is-emirleri/{id}", id))
				.andExpect(jsonPath("$.durum").value("KAPANDI"))
				.andExpect(jsonPath("$.kapanisZamani").isNotEmpty());
	}

	@Test
	void stokYetersizseKapatma409Doner() throws Exception {
		String id = isEmriAcVeIdAl("100.00");
		Long parcaId = parcaOlustur(1, "250.00");
		kalemEkle(id, parcaId, 3).andExpect(status().isOk());

		mockMvc.perform(post("/api/is-emirleri/{id}/kapat", id))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.kod").value("YETERSIZ_STOK"));
	}

	@Test
	void kapaliIsEmriIkinciKezKapatilirsaVeyaParcaEklenirse409Doner() throws Exception {
		String id = isEmriAcVeIdAl("100.00");
		Long parcaId = parcaOlustur(5, "250.00");
		mockMvc.perform(post("/api/is-emirleri/{id}/kapat", id)).andExpect(status().isOk());

		mockMvc.perform(post("/api/is-emirleri/{id}/kapat", id))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.kod").value("ISEMRI_DURUMU_UYGUN_DEGIL"));
		kalemEkle(id, parcaId, 1)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.kod").value("ISEMRI_DURUMU_UYGUN_DEGIL"));
	}

	@Test
	void olmayanIsEmriKapatilirsa404Doner() throws Exception {
		mockMvc.perform(post("/api/is-emirleri/{id}/kapat", 999_999))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.kod").value("KAYIT_BULUNAMADI"));
	}

}
