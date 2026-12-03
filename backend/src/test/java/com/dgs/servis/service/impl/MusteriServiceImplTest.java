
package com.dgs.servis.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.dgs.servis.dto.MusteriOlusturRequest;
import com.dgs.servis.dto.MusteriResponse;
import com.dgs.servis.entity.Musteri;
import com.dgs.servis.exception.KayitBulunamadiException;
import com.dgs.servis.repository.MusteriRepository;
import static org.mockito.Mockito.times;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.dgs.servis.exception.GecersizSiralamaAlaniException;

@ExtendWith(MockitoExtension.class)
class MusteriServiceImplTest {

    @Mock
    private MusteriRepository musteriRepository;

    private MusteriServiceImpl musteriService;

    @BeforeEach
    void kur() {
        musteriService = new MusteriServiceImpl(musteriRepository);
    }

    @Test
    void musteriBasariylaOlusturulur() {
        when(musteriRepository.save(any(Musteri.class)))
                .thenAnswer(cagri -> cagri.getArgument(0));

        MusteriOlusturRequest istek = new MusteriOlusturRequest(
                " Ayşe ", " Yılmaz ", "05551234567", "ayse@example.com");

        MusteriResponse yanit = musteriService.olustur(istek);

        assertEquals("Ayşe", yanit.ad());
        assertEquals("Yılmaz", yanit.soyad());
        assertEquals("05551234567", yanit.telefon());

        verify(musteriRepository).save(any(Musteri.class));
    }

    @Test
    void bulunamayanMusteriIcinHataFirlatilir() {
        when(musteriRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(KayitBulunamadiException.class,
                () -> musteriService.idIleGetir(99L));

        verify(musteriRepository, never()).save(any());
    }
    @Test
void musteriListesiSayfaliGetirilir() {
    Pageable pageable = PageRequest.of(0, 10, Sort.by("ad"));

    Musteri musteri = new Musteri(
            "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");

    when(musteriRepository.findAll(pageable))
            .thenReturn(new PageImpl<>(List.of(musteri), pageable, 1));

    Page<MusteriResponse> sonuc = musteriService.tumunuListele(pageable);

    assertEquals(1, sonuc.getTotalElements());
    assertEquals("Ayşe", sonuc.getContent().get(0).ad());
    verify(musteriRepository).findAll(pageable);
}

@Test
void gecersizSiralamaAlaniReddedilir() {
    Pageable pageable = PageRequest.of(0, 20, Sort.by("sifre"));

    assertThrows(GecersizSiralamaAlaniException.class,
            () -> musteriService.tumunuListele(pageable));

    verify(musteriRepository, never()).findAll(any(Pageable.class));
}

@Test
void gecerliSiralamaAlaniKabulEdilir() {
    Pageable pageable = PageRequest.of(0, 20, Sort.by("soyad"));

    when(musteriRepository.findAll(pageable))
            .thenReturn(Page.empty(pageable));

    Page<MusteriResponse> sonuc = musteriService.tumunuListele(pageable);

    assertEquals(0, sonuc.getTotalElements());
    verify(musteriRepository, times(1)).findAll(pageable);
}
}
