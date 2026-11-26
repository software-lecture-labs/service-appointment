package com.dgs.servis.service.impl;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.Parca;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.mapper.IsEmriMapper;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.IsEmriRepository;
import com.dgs.servis.repository.ParcaRepository;
import com.dgs.servis.service.IsEmriService;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IsEmriServiceImpl implements IsEmriService {

	private final IsEmriRepository isEmriRepository;
	private final AracRepository aracRepository;
	private final ParcaRepository parcaRepository;
	private final IsEmriMapper isEmriMapper;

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
	 * böylece biri diğerinin adedini ezmez. İş emrini kapatma da aynı kilidi kullanacak.
	 */
	@Override
	@Transactional
	public IsEmriYaniti parcaEkle(Long isEmriId, KalemEkleIstegi istek) {
		IsEmri isEmri = isEmriRepository.kilitleyerekGetir(isEmriId)
				.orElseThrow(() -> new KayitBulunamadiException("İş emri", isEmriId));
		Parca parca = parcaRepository.findById(istek.parcaId())
				.orElseThrow(() -> new KayitBulunamadiException("Parça", istek.parcaId()));
		isEmri.kalemEkle(parca.getId(), istek.adet(), parca.getBirimFiyat());
		return isEmriMapper.toYanit(isEmri);
	}

}
