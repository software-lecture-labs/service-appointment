
package com.dgs.servis.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;

class RandevuTest {

    private Arac aracOlustur() {
        Musteri musteri = new Musteri(
                "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");

        return new Arac("34ABC123", "Mercedes", "300 TD", musteri);
    }

    @Test
    void aracOlmadanRandevuOlusturulamaz() {
        assertThrows(IllegalArgumentException.class,
                () -> new Randevu(null, OffsetDateTime.now().plusDays(1), "Bakım"));
    }

    @Test
    void randevuZamaniNullOlamaz() {
        assertThrows(IllegalArgumentException.class,
                () -> new Randevu(aracOlustur(), null, "Bakım"));
    }

    @Test
    void servisTalebiBosOlamaz() {
        assertThrows(IllegalArgumentException.class,
                () -> new Randevu(aracOlustur(), OffsetDateTime.now().plusDays(1), "   "));
    }

    @Test
    void servisTalebiBesYuzKarakteriGecemez() {
        String uzunTalep = "A".repeat(501);

        assertThrows(IllegalArgumentException.class,
                () -> new Randevu(aracOlustur(), OffsetDateTime.now().plusDays(1), uzunTalep));
    }

    @Test
    void servisTalebindekiBosluklarTemizlenir() {
        Randevu randevu = new Randevu(
                aracOlustur(), OffsetDateTime.now().plusDays(1), "  Periyodik bakım  ");

        assertEquals("Periyodik bakım", randevu.getServisTalebi());
        assertEquals(RandevuDurumu.PLANLANDI, randevu.getDurum());
    }

    @Test
    void randevuIptalEdilinceDurumuDegisir() {
        Randevu randevu = new Randevu(
                aracOlustur(), OffsetDateTime.now().plusDays(1), "Periyodik bakım");

        randevu.iptalEt();

        assertEquals(RandevuDurumu.IPTAL_EDILDI, randevu.getDurum());
    }
}
