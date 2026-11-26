package com.dgs.servis.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.dgs.servis.TestcontainersConfiguration;
import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.entity.Arac;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.IsEmriRepository;
import com.dgs.servis.repository.MusteriRepository;
import com.dgs.servis.repository.ParcaRepository;
import com.dgs.servis.service.IsEmriService;

/**
 * İş emri servisini gerçek PostgreSQL ve Flyway şemasıyla uçtan uca dener: transaction sınırları,
 * tembel yüklenen kalemlerin yanıta çevrilmesi ve satır kilidiyle eşzamanlı eklemelerin sırayla işlenmesi.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class IsEmriServiceIntegrationTest {

	@Autowired
	private IsEmriService servis;

	@Autowired
	private IsEmriRepository isEmriRepository;

	@Autowired
	private AracRepository aracRepository;

	@Autowired
	private MusteriRepository musteriRepository;

	@Autowired
	private ParcaRepository parcaRepository;

	private Musteri musteri;
	private Arac arac;
	private Parca parca;

	@BeforeEach
	void hazirla() {
		musteri = musteriRepository.save(new Musteri("Deniz", "Yılmaz", "05551234567", null));
		arac = aracRepository
				.save(new Arac("T" + UUID.randomUUID().toString().substring(0, 8), "Marka", "Model", musteri));
		parca = parcaRepository.save(new Parca("P-" + UUID.randomUUID().toString().substring(0, 8), "Filtre", 10,
				new BigDecimal("250.00")));
	}

	@AfterEach
	void temizle() {
		isEmriRepository.deleteAll();
		parcaRepository.deleteById(parca.getId());
		aracRepository.deleteById(arac.getId());
		musteriRepository.deleteById(musteri.getId());
	}

	@Test
	void isEmriAcilirParcaEklenirVeKalemleriyleBirlikteOkunur() {
		IsEmriYaniti acilan = servis
				.olustur(new IsEmriOlusturIstegi(arac.getId(), "Periyodik bakım", new BigDecimal("500")));
		servis.parcaEkle(acilan.id(), new KalemEkleIstegi(parca.getId(), 2));

		IsEmriYaniti okunan = servis.getir(acilan.id());

		assertThat(okunan.kalemler()).hasSize(1);
		assertThat(okunan.kalemler().get(0).parcaId()).isEqualTo(parca.getId());
		assertThat(okunan.kalemler().get(0).adet()).isEqualTo(2);
		assertThat(okunan.parcaTutari()).isEqualByComparingTo("500.00");
		assertThat(okunan.acilisZamani()).isNotNull();
		assertThat(okunan.kapanisZamani()).isNull();
	}

	@Test
	void parcaEklemekStoguDegistirmez() {
		IsEmriYaniti acilan = servis.olustur(new IsEmriOlusturIstegi(arac.getId(), "x", BigDecimal.ZERO));

		servis.parcaEkle(acilan.id(), new KalemEkleIstegi(parca.getId(), 9));

		assertThat(parcaRepository.findById(parca.getId()).orElseThrow().getStokAdedi()).isEqualTo(10);
	}

	@Test
	void olmayanAracIcinIsEmriAcilamazVeKayitOlusmaz() {
		long olmayanArac = arac.getId() + 100_000;

		assertThatThrownBy(() -> servis.olustur(new IsEmriOlusturIstegi(olmayanArac, "x", BigDecimal.ZERO)))
				.isInstanceOf(KayitBulunamadiException.class);
		assertThat(isEmriRepository.count()).isZero();
	}

	/** Satır kilidi olmasaydı iki ekleme aynı eski adedi okuyup biri diğerini ezerdi (kayıp güncelleme). */
	@Test
	void ayniIsEmrineAyniAndaYapilanEklemelerBirbirininAdediniEzmez() throws Exception {
		int eszamanliIstek = 8;
		IsEmriYaniti acilan = servis.olustur(new IsEmriOlusturIstegi(arac.getId(), "x", BigDecimal.ZERO));
		CountDownLatch baslangic = new CountDownLatch(1);
		ExecutorService havuz = Executors.newFixedThreadPool(eszamanliIstek);
		try {
			List<Future<IsEmriYaniti>> sonuclar = new ArrayList<>();
			for (int i = 0; i < eszamanliIstek; i++) {
				sonuclar.add(havuz.submit(() -> {
					baslangic.await();
					return servis.parcaEkle(acilan.id(), new KalemEkleIstegi(parca.getId(), 1));
				}));
			}
			baslangic.countDown();
			for (Future<IsEmriYaniti> sonuc : sonuclar) {
				sonuc.get(30, TimeUnit.SECONDS);
			}
		}
		finally {
			havuz.shutdownNow();
		}

		IsEmriYaniti son = servis.getir(acilan.id());
		assertThat(son.kalemler()).hasSize(1);
		assertThat(son.kalemler().get(0).adet()).isEqualTo(eszamanliIstek);
	}

}
