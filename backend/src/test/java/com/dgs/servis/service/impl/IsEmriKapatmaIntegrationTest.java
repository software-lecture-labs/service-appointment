package com.dgs.servis.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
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
import com.dgs.servis.dto.isemri.FaturaYaniti;
import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.entity.Arac;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.IsEmriDurumu;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.exception.IsEmriDurumuUygunDegilException;
import com.dgs.servis.exception.YetersizStokException;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.FaturaRepository;
import com.dgs.servis.repository.IsEmriRepository;
import com.dgs.servis.repository.MusteriRepository;
import com.dgs.servis.repository.ParcaRepository;
import com.dgs.servis.service.IsEmriService;

/**
 * İş emrini kapatma işleminin (stok düşme + fatura + durum değişikliği) tek transaction olarak gerçekten
 * çalıştığını gerçek PostgreSQL üzerinde doğrular. Asıl kanıtlanan: işlem yarıda başarısız olursa hiçbir şey
 * kalıcı olmaz; eşzamanlı isteklerde stok eksiye düşmez, aynı iş emri iki kez faturalanmaz, kilitleme sırası
 * yüzünden deadlock oluşmaz.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class IsEmriKapatmaIntegrationTest {

	private static final BigDecimal ISCILIK = new BigDecimal("100.00");

	@Autowired
	private IsEmriService servis;

	@Autowired
	private IsEmriRepository isEmriRepository;

	@Autowired
	private FaturaRepository faturaRepository;

	@Autowired
	private ParcaRepository parcaRepository;

	@Autowired
	private AracRepository aracRepository;

	@Autowired
	private MusteriRepository musteriRepository;

	private Musteri musteri;
	private Arac arac;
	private final List<Parca> olusanParcalar = new ArrayList<>();

	@BeforeEach
	void hazirla() {
		musteri = musteriRepository.save(new Musteri("Deniz", "Yılmaz", "05551234567", null));
		arac = aracRepository
				.save(new Arac("T" + UUID.randomUUID().toString().substring(0, 8), "Marka", "Model", musteri));
	}

	@AfterEach
	void temizle() {
		faturaRepository.deleteAll();
		isEmriRepository.deleteAll();
		olusanParcalar.forEach(parca -> parcaRepository.deleteById(parca.getId()));
		olusanParcalar.clear();
		aracRepository.deleteById(arac.getId());
		musteriRepository.deleteById(musteri.getId());
	}

	private Parca parcaOlustur(int stok, String fiyat) {
		Parca parca = parcaRepository.save(new Parca("P-" + UUID.randomUUID().toString().substring(0, 8), "Parça",
				stok, new BigDecimal(fiyat)));
		olusanParcalar.add(parca);
		return parca;
	}

	/** Verilen parçalarla (sırasıyla ve adetleriyle) açık bir iş emri hazırlar. */
	private long isEmriHazirla(Object... parcaVeAdet) {
		long isEmriId = servis.olustur(new IsEmriOlusturIstegi(arac.getId(), "Bakım", ISCILIK)).id();
		for (int i = 0; i < parcaVeAdet.length; i += 2) {
			servis.parcaEkle(isEmriId,
					new KalemEkleIstegi(((Parca) parcaVeAdet[i]).getId(), (Integer) parcaVeAdet[i + 1]));
		}
		return isEmriId;
	}

	private int stok(Parca parca) {
		return parcaRepository.findById(parca.getId()).orElseThrow().getStokAdedi();
	}

	private IsEmri isEmri(long id) {
		return isEmriRepository.findById(id).orElseThrow();
	}

	/** İki işi aynı anda başlatır ve her birinin sonucunu (değer ya da fırlattığı hata) döndürür. */
	private <T> List<Object> ayniAndaCalistir(List<Callable<T>> isler) throws Exception {
		CountDownLatch baslangic = new CountDownLatch(1);
		ExecutorService havuz = Executors.newFixedThreadPool(isler.size());
		try {
			List<Future<T>> sonuclar = new ArrayList<>();
			for (Callable<T> is : isler) {
				sonuclar.add(havuz.submit(() -> {
					baslangic.await();
					return is.call();
				}));
			}
			baslangic.countDown();
			List<Object> cikti = new ArrayList<>();
			for (Future<T> sonuc : sonuclar) {
				try {
					cikti.add(sonuc.get(30, TimeUnit.SECONDS));
				}
				catch (ExecutionException hata) {
					cikti.add(hata.getCause());
				}
			}
			return cikti;
		}
		finally {
			havuz.shutdownNow();
		}
	}

	@Test
	void kapatmaStoklariDuserFaturaKesilirVeIsEmriKapanir() {
		Parca birinci = parcaOlustur(10, "10.00");
		Parca ikinci = parcaOlustur(5, "20.00");
		long isEmriId = isEmriHazirla(birinci, 3, ikinci, 2);

		FaturaYaniti fatura = servis.kapat(isEmriId);

		assertThat(stok(birinci)).isEqualTo(7);
		assertThat(stok(ikinci)).isEqualTo(3);
		assertThat(fatura.parcaTutari()).isEqualByComparingTo("70.00");
		assertThat(fatura.toplamTutar()).isEqualByComparingTo("170.00");
		assertThat(faturaRepository.findByIsEmriId(isEmriId)).isPresent();
		assertThat(isEmri(isEmriId).getDurum()).isEqualTo(IsEmriDurumu.KAPANDI);
		assertThat(isEmri(isEmriId).getKapanisZamani()).isNotNull();
	}

	/** Projenin transaction kanıtı: ikinci parçanın stoğu yetmeyince birinci parçanın düşümü de geri alınır. */
	@Test
	void birParcaninStoguYetersizseHicbirDegisiklikKalıcıOlmaz() {
		Parca yeterli = parcaOlustur(10, "10.00");
		Parca yetersiz = parcaOlustur(5, "20.00");
		long isEmriId = isEmriHazirla(yeterli, 3, yetersiz, 10);

		assertThatThrownBy(() -> servis.kapat(isEmriId)).isInstanceOf(YetersizStokException.class);

		assertThat(stok(yeterli)).as("ilk parçanın düşümü geri alınmış olmalı").isEqualTo(10);
		assertThat(stok(yetersiz)).isEqualTo(5);
		assertThat(isEmri(isEmriId).getDurum()).isEqualTo(IsEmriDurumu.ACIK);
		assertThat(isEmri(isEmriId).getKapanisZamani()).isNull();
		assertThat(faturaRepository.findByIsEmriId(isEmriId)).isEmpty();
		assertThat(faturaRepository.count()).isZero();
	}

	@Test
	void geriAlinanKapatmadanSonraStokYeterliOlunca_ayniIsEmriKapatilabilir() {
		Parca parca = parcaOlustur(2, "10.00");
		long isEmriId = isEmriHazirla(parca, 5);
		assertThatThrownBy(() -> servis.kapat(isEmriId)).isInstanceOf(YetersizStokException.class);

		parcaRepository.saveAndFlush(stokEkle(parca, 10));
		FaturaYaniti fatura = servis.kapat(isEmriId);

		assertThat(stok(parca)).isEqualTo(7);
		assertThat(fatura.isEmriId()).isEqualTo(isEmriId);
		assertThat(isEmri(isEmriId).getDurum()).isEqualTo(IsEmriDurumu.KAPANDI);
	}

	private Parca stokEkle(Parca parca, int adet) {
		Parca guncel = parcaRepository.findById(parca.getId()).orElseThrow();
		guncel.stokEkle(adet);
		return guncel;
	}

	@Test
	void ikinciKapatmaReddedilirStokBirKezDuserTekFaturaKalir() {
		Parca parca = parcaOlustur(10, "10.00");
		long isEmriId = isEmriHazirla(parca, 4);
		servis.kapat(isEmriId);

		assertThatThrownBy(() -> servis.kapat(isEmriId)).isInstanceOf(IsEmriDurumuUygunDegilException.class);

		assertThat(stok(parca)).isEqualTo(6);
		assertThat(faturaRepository.count()).isEqualTo(1);
	}

	@Test
	void kapananIsEmrineParcaEklenemez() {
		Parca parca = parcaOlustur(10, "10.00");
		long isEmriId = isEmriHazirla(parca, 1);
		servis.kapat(isEmriId);

		assertThatThrownBy(() -> servis.parcaEkle(isEmriId, new KalemEkleIstegi(parca.getId(), 1)))
				.isInstanceOf(IsEmriDurumuUygunDegilException.class);
	}

	@Test
	void ayniIsEmriAyniAndaIkiKezKapatilirsaBiriBasarirDigeriReddedilir() throws Exception {
		Parca parca = parcaOlustur(10, "10.00");
		long isEmriId = isEmriHazirla(parca, 4);

		List<Object> sonuclar = ayniAndaCalistir(List.of(() -> servis.kapat(isEmriId), () -> servis.kapat(isEmriId)));

		assertThat(sonuclar).filteredOn(sonuc -> sonuc instanceof FaturaYaniti).hasSize(1);
		assertThat(sonuclar).filteredOn(sonuc -> sonuc instanceof IsEmriDurumuUygunDegilException).hasSize(1);
		assertThat(stok(parca)).isEqualTo(6);
		assertThat(faturaRepository.count()).isEqualTo(1);
	}

	@Test
	void ikiIsEmriAyniSonStoguIsterseBiriBasarirDigeriYetersizStokAlirVeStokEksiyeDusmez() throws Exception {
		Parca parca = parcaOlustur(5, "10.00");
		long birinci = isEmriHazirla(parca, 5);
		long ikinci = isEmriHazirla(parca, 5);

		List<Object> sonuclar = ayniAndaCalistir(List.of(() -> servis.kapat(birinci), () -> servis.kapat(ikinci)));

		assertThat(sonuclar).filteredOn(sonuc -> sonuc instanceof FaturaYaniti).hasSize(1);
		assertThat(sonuclar).filteredOn(sonuc -> sonuc instanceof YetersizStokException).hasSize(1);
		assertThat(stok(parca)).isZero();
		assertThat(faturaRepository.count()).isEqualTo(1);
	}

	/** Parçalar id sırasıyla kilitlendiği için ters sırada isteyen iki iş emri birbirini kilitleyemez. */
	@Test
	void parcalariTersSiradaIsteyenIsEmirleriAyniAndaKapatilinca_deadlockOlmaz() throws Exception {
		Parca ilk = parcaOlustur(1000, "10.00");
		Parca son = parcaOlustur(1000, "20.00");
		int tur = 10;
		for (int i = 0; i < tur; i++) {
			long birinci = isEmriHazirla(ilk, 1, son, 1);
			long ikinci = isEmriHazirla(son, 1, ilk, 1);

			List<Object> sonuclar = ayniAndaCalistir(
					List.of(() -> servis.kapat(birinci), () -> servis.kapat(ikinci)));

			assertThat(sonuclar).as("tur %d", i).allMatch(sonuc -> sonuc instanceof FaturaYaniti);
		}

		assertThat(stok(ilk)).isEqualTo(1000 - 2 * tur);
		assertThat(stok(son)).isEqualTo(1000 - 2 * tur);
		assertThat(faturaRepository.count()).isEqualTo(2L * tur);
	}

}
