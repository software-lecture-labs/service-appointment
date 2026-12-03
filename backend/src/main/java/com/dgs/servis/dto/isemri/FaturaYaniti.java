package com.dgs.servis.dto.isemri;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record FaturaYaniti(
		Long id,
		Long isEmriId,
		String faturaNo,
		BigDecimal parcaTutari,
		BigDecimal iscilikTutari,
		BigDecimal toplamTutar,
		OffsetDateTime kesimZamani) {
}
