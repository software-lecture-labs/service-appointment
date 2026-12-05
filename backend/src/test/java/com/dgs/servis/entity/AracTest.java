
package com.dgs.servis.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AracTest {

    private Musteri musteriOlustur() {
        return new Musteri(
                "Ayşe", "Yılmaz", "05551234567", "ayse@example.com");
    }

    @Test
    void plakaBosOlamaz() {
        assertThrows(IllegalArgumentException.class,
                () -> new Arac("   ", "Mercedes", "300 TD", musteriOlustur()));
    }

    @Test
    void plakaNullOlamaz() {
        assertThrows(IllegalArgumentException.class,
                () -> new Arac(null, "Mercedes", "300 TD", musteriOlustur()));
    }

    @Test
    void plakaBuyukHarfeCevrilirVeBosluklarSilinir() {
        Arac arac = new Arac(
                " 34 bb 1965 ", "Mercedes", "300 TD", musteriOlustur());

        assertEquals("34BB1965", arac.getPlaka());
    }

@Test
void musteriOlmadanAracOlusturulamaz() {
    assertThrows(IllegalArgumentException.class,
            () -> new Arac("34ABC123", "Mercedes", "300 TD", null));
}

@Test
void plakaOnBesKarakterdenUzunOlamaz() {
    assertThrows(IllegalArgumentException.class,
            () -> new Arac("1234567890123456", "Mercedes", "300 TD", musteriOlustur()));
}

@Test
void markaBosOlamaz() {
    assertThrows(IllegalArgumentException.class,
            () -> new Arac("34ABC123", "  ", "300 TD", musteriOlustur()));
}

@Test
void modelNullOlamaz() {
    assertThrows(IllegalArgumentException.class,
            () -> new Arac("34ABC123", "Mercedes", null, musteriOlustur()));
}

@Test
void markaVeModelBasindakiSondakiBosluklarTemizlenir() {
    Arac arac = new Arac(
            "34ABC123", " Mercedes ", " 300 TD ", musteriOlustur());

    assertEquals("Mercedes", arac.getMarka());
    assertEquals("300 TD", arac.getModel());
}

}
