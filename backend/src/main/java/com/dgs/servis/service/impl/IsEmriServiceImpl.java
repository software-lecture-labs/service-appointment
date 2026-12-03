package com.dgs.servis.service.impl;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dgs.servis.dto.isemri.FaturaYaniti;
import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.entity.Fatura;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.IsEmriKalem;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.mapper.FaturaMapper;
import com.dgs.servis.mapper.IsEmriMapper;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.FaturaRepository;
import com.dgs.servis.repository.IsEmriRepository;
import com.dgs.servis.repository.ParcaRepository;
import com.dgs.servis.service.IsEmriService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IsEmriServiceImpl implements IsEmriService {

	/**
	 * Fatura numarasındaki yıl, işletmenin yerel saatine göre belirlenir. UTC kullanılsaydı 1 Ocak'ta Türkiye
	 * saatiyle 00:00-03:00 arasında kesilen faturalar önceki yılın numarasını alırdı.
	 */
	private static final ZoneId FATURA_ZAMAN_DILIMI = ZoneId.of("Europe/Istanbul");

	private final IsEmriRepository isEmriRepository;
	private final AracRepository aracRepository;
	private final ParcaRepository parcaRepository;
	private final FaturaRepository faturaRepository;
	private final IsEmriMapper isEmriMapper;
	private final FaturaMapper faturaMapper;
	private final Clock clock;

	@Override
	@Transactional
	public IsEmriYaniti olustur(IsEmriOlusturIstegi istek) {
		if (!aracRepository.existsById(istek.aracId())) {
			throw new KayitBulunamadiException("Araç", istek.aracId());
		}
		IsEmri kaydedilen = isEmriRepository
				.save(new IsEmri(istek.aracId(), istek.aciklama(), istek.iscilikUcreti()));
		return isEmriMapper.toYanit(kaydedilen);
	}

	@Override
	public IsEmriYaniti getir(Long id) {
		return isEmriMapper.toYanit(isEmriRepository.findById(id)
				.orElseThrow(() -> new KayitBulunamadiException("İş emri", id)));
	}

	/**
	 * İş emri satırı kilitlenerek okunur: aynı iş emrine aynı anda yapılan iki ekleme sırayla işlenir,
	 * böylece biri diğerinin adedini ezmez. İş emrini kapatma da aynı kilidi kullanır.
	 */
	@Override
	@Transactional
	public IsEmriYaniti parcaEkle(Long isEmriId, KalemEkleIstegi istek) {
		IsEmri isEmri = isEmriKilitle(isEmriId);
		Parca parca = parcaRepository.findById(istek.parcaId())
				.orElseThrow(() -> new KayitBulunamadiException("Parça", istek.parcaId()));
		isEmri.kalemEkle(parca.getId(), istek.adet(), parca.getBirimFiyat());
		return isEmriMapper.toYanit(isEmri);
	}

	/**
	 * Tek transaction'da, sırasıyla: iş emrini kilitle, durumunu kontrol edip kapat, parçaları id sırasıyla
	 * kilitleyip stoğu düş, faturayı kes. Bu sırada fırlayan her {@link RuntimeException} (yetersiz stok dahil)
	 * transaction'ı geri alır; değişiklikler veritabanına yalnızca hepsi başarılıysa, commit anında yazılır.
	 *
	 * <p>Kilitler: iş emri satırı kilitli olduğu için aynı iş emri iki kez eşzamanlı kapatılsa bile ikincisi
	 * beklemek zorunda kalır ve ilkinin kapattığını görüp reddedilir. Parçalar id sırasıyla kilitlendiği için iki
	 * iş emri aynı parçaları ters sırada istese de deadlock oluşmaz.
	 */
	@Override
	@Transactional
	public FaturaYaniti kapat(Long isEmriId) {
		IsEmri isEmri = isEmriKilitle(isEmriId);
		OffsetDateTime simdi = OffsetDateTime.now(clock);
		isEmri.kapat(simdi);

		stoklariDus(isEmri.getKalemler());

		String faturaNo = "F-%d-%06d".formatted(simdi.atZoneSameInstant(FATURA_ZAMAN_DILIMI).getYear(), faturaRepository.sonrakiFaturaSayisi());
		Fatura fatura = faturaRepository.save(new Fatura(isEmri.getId(), faturaNo, isEmri.parcaTutari(),
				isEmri.getIscilikUcreti(), simdi));
		return faturaMapper.toYanit(fatura);
	}

	private void stoklariDus(List<IsEmriKalem> kalemler) {
		if (kalemler.isEmpty()) {
			return;
		}
		List<Long> parcaIdleri = kalemler.stream().map(IsEmriKalem::getParcaId).toList();
		Map<Long, Parca> parcalar = parcaRepository.kilitleyerekGetirHepsi(parcaIdleri).stream()
				.collect(Collectors.toMap(Parca::getId, Function.identity()));
		for (IsEmriKalem kalem : kalemler) {
			parcalar.get(kalem.getParcaId()).stokDus(kalem.getAdet());
		}
	}

	private IsEmri isEmriKilitle(Long isEmriId) {
		return isEmriRepository.kilitleyerekGetir(isEmriId)
				.orElseThrow(() -> new KayitBulunamadiException("İş emri", isEmriId));
	}

}
