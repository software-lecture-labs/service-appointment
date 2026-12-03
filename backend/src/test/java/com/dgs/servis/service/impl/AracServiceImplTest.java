
package com.dgs.servis.service.impl;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.dgs.servis.dto.AracOlusturRequest;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.exception.KayitZatenVarException;
import com.dgs.servis.repository.AracRepository;
import com.dgs.servis.repository.MusteriRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.dgs.servis.dto.AracResponse;
import com.dgs.servis.entity.Arac;
import com.dgs.servis.exception.GecersizSiralamaAlaniException;

@ExtendWith(MockitoExtension.class)
class AracServiceImplTest {

    @Mock
    private AracRepository aracRepository;

    @Mock
    private MusteriRepository musteriRepository;

    private AracServiceImpl aracService;

    @BeforeEach
    void kur() {
        aracService = new AracServiceImpl(aracRepository, musteriRepository);
    }

    @Test
    void musteriBulunamazsaAracKaydedilmez() {
        when(musteriRepository.findById(99L))
                .thenReturn(Optional.empty());

        AracOlusturRequest istek =
                new AracOlusturRequest(99L, "34ABC123", "Mercedes", "300 TD");

        assertThrows(KayitBulunamadiException.class,
                () -> aracService.olustur(istek));

        verify(aracRepository, never()).save(any());
    }

    @Test
    void ayniPlakaylaIkinciAracOlusturulamaz() {
        Musteri musteri = new Musteri(
                "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");

        when(musteriRepository.findById(1L))
                .thenReturn(Optional.of(musteri));

        when(aracRepository.existsByPlaka("34ABC123"))
                .thenReturn(true);

        AracOlusturRequest istek =
                new AracOlusturRequest(1L, "34abc123", "Mercedes", "300 TD");

        assertThrows(KayitZatenVarException.class,
                () -> aracService.olustur(istek));

        verify(aracRepository, never()).save(any());
    }

@Test
void aracBasariylaOlusturulurVePlakaNormalizeEdilir() {
    Musteri musteri = new Musteri(
            "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");

    when(musteriRepository.findById(1L))
            .thenReturn(Optional.of(musteri));

    when(aracRepository.save(any(Arac.class)))
            .thenAnswer(cagri -> cagri.getArgument(0));

    AracOlusturRequest istek = new AracOlusturRequest(
            1L, "34 abc 123", "Mercedes", "300 TD");

    AracResponse yanit = aracService.olustur(istek);

    assertEquals("34ABC123", yanit.plaka());
    assertEquals("Mercedes", yanit.marka());
    assertEquals("300 TD", yanit.model());

    verify(aracRepository).existsByPlaka("34ABC123");
    verify(aracRepository).save(any(Arac.class));
}

@Test
void gecersizSiralamaAlaniReddedilir() {
    Pageable pageable = PageRequest.of(
            0, 20, Sort.by("bilinmeyenAlan"));

    assertThrows(GecersizSiralamaAlaniException.class,
            () -> aracService.tumunuListele(pageable));

    verify(aracRepository, never()).findAll(any(Pageable.class));
}

@Test
void aracBulunamazsaHataFirlatilir() {
    when(aracRepository.findById(99L))
            .thenReturn(Optional.empty());

    assertThrows(KayitBulunamadiException.class,
            () -> aracService.idIleGetir(99L));
}

@Test
void gecerliSiralamaAlaniKabulEdilir() {
    Pageable pageable = PageRequest.of(
            0, 20, Sort.by("plaka"));

    when(aracRepository.findAll(pageable))
            .thenReturn(org.springframework.data.domain.Page.empty(pageable));

    assertEquals(0, aracService.tumunuListele(pageable).getTotalElements());

    verify(aracRepository).findAll(pageable);
}

}
