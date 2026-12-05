
package com.dgs.servis.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.dgs.servis.entity.Arac;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.entity.Randevu;
import com.dgs.servis.entity.RandevuDurumu;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.RandevuRepository;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.dgs.servis.exception.GecersizSiralamaAlaniException;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;

import com.dgs.servis.dto.RandevuOlusturRequest;
import com.dgs.servis.dto.RandevuResponse;
import org.springframework.data.domain.Page;
import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

import com.dgs.servis.exception.KayitZatenVarException;

@ExtendWith(MockitoExtension.class)
class RandevuServiceImplTest {

    @Mock
    private AracRepository aracRepository;

    @Mock
    private RandevuRepository randevuRepository;

    private RandevuServiceImpl randevuService;

    @BeforeEach
    void kur() {
        randevuService = new RandevuServiceImpl(
                aracRepository, randevuRepository);
    }

    private Arac aracOlustur() {
        Musteri musteri = new Musteri(
                "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");

        return new Arac("34ABC123", "Mercedes", "300 TD", musteri);
    }

    @Test
    void bulunamayanAracIcinRandevuOlusturulamaz() {
        when(aracRepository.findById(99L))
                .thenReturn(Optional.empty());

        var istek = new com.dgs.servis.dto.RandevuOlusturRequest(
                99L, OffsetDateTime.now().plusDays(1), "Periyodik bakım");

        assertThrows(KayitBulunamadiException.class,
                () -> randevuService.olustur(istek));
    }

    @Test
    void bulunamayanRandevuIcinHataFirlatilir() {
        when(randevuRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(KayitBulunamadiException.class,
                () -> randevuService.idIleGetir(99L));
    }

    @Test
    void randevuIptalEdilinceDurumuDegisir() {
        Randevu randevu = new Randevu(
                aracOlustur(),
                OffsetDateTime.now().plusDays(1),
                "Periyodik bakım");

        when(randevuRepository.findById(1L))
                .thenReturn(Optional.of(randevu));

        randevuService.iptalEt(1L);

        assertEquals(RandevuDurumu.IPTAL_EDILDI, randevu.getDurum());
        verify(randevuRepository).findById(1L);
    }

@Test
void gecersizSiralamaAlaniReddedilir() {
    Pageable pageable = PageRequest.of(
            0, 20, Sort.by("bilinmeyenAlan"));

    assertThrows(GecersizSiralamaAlaniException.class,
            () -> randevuService.tumunuListele(pageable));

    verify(randevuRepository, never())
            .findAll(any(Pageable.class));
}

@Test
void bulunamayanRandevuIptalEdilemez() {
    when(randevuRepository.findById(99L))
            .thenReturn(Optional.empty());

    assertThrows(KayitBulunamadiException.class,
            () -> randevuService.iptalEt(99L));

    verify(randevuRepository).findById(99L);
}

@Test
void randevuBasariylaOlusturulur() {
    Arac arac = aracOlustur();
    OffsetDateTime zaman = OffsetDateTime.now().plusDays(1);

    when(aracRepository.findById(1L))
            .thenReturn(Optional.of(arac));

    when(randevuRepository.saveAndFlush(any(Randevu.class)))
            .thenAnswer(cagri -> cagri.getArgument(0));

    RandevuOlusturRequest istek = new RandevuOlusturRequest(
            1L, zaman, "  Periyodik bakım  ");

    RandevuResponse yanit = randevuService.olustur(istek);

    assertNotNull(yanit);
    assertEquals("Periyodik bakım", yanit.servisTalebi());
    assertEquals(RandevuDurumu.PLANLANDI, yanit.durum());
    assertEquals(zaman, yanit.randevuZamani());

    verify(randevuRepository).saveAndFlush(any(Randevu.class));
}

@Test
void gecerliSiralamaAlaniKabulEdilir() {
    Pageable pageable = PageRequest.of(
            0, 20, Sort.by("randevuZamani"));

    when(randevuRepository.findAll(pageable))
            .thenReturn(Page.empty(pageable));

    Page<RandevuResponse> sonuc =
            randevuService.tumunuListele(pageable);

    assertEquals(0, sonuc.getTotalElements());
    verify(randevuRepository).findAll(pageable);
}

@Test
void ayniAracVeSaatteRandevuCakismasiReddedilir() {
    Arac arac = aracOlustur();
    OffsetDateTime zaman = OffsetDateTime.now().plusDays(1);

    when(aracRepository.findById(1L))
            .thenReturn(Optional.of(arac));

    ConstraintViolationException ihlal =
            new ConstraintViolationException(
                    "Randevu çakışması",
                    new SQLException("Unique index ihlali"),
                    "uq_randevular_aktif_arac_zaman");

    DataIntegrityViolationException veritabaniHatasi =
            new DataIntegrityViolationException(
                    "Tekrarlanan randevu", ihlal);

    when(randevuRepository.saveAndFlush(any(Randevu.class)))
            .thenThrow(veritabaniHatasi);

    RandevuOlusturRequest istek =
            new RandevuOlusturRequest(
                    1L, zaman, "Periyodik bakım");

    assertThrows(KayitZatenVarException.class,
            () -> randevuService.olustur(istek));

    verify(randevuRepository).saveAndFlush(any(Randevu.class));
}

}
