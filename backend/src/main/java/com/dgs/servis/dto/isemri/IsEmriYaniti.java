package com.dgs.servis.dto.isemri;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import com.dgs.servis.entity.IsEmriDurumu;

public record IsEmriYaniti(
		Long id,
		Long aracId,
		String aciklama,
		IsEmriDurumu durum,
		BigDecimal iscilikUcreti,
		BigDecimal parcaTutari,
		List<KalemYaniti> kalemler,
		OffsetDateTime acilisZamani,
		OffsetDateTime kapanisZamani) {
}
