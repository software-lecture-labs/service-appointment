package com.dgs.servis.dto.isemri;

import java.math.BigDecimal;

public record KalemYaniti(
		Long parcaId,
		int adet,
		BigDecimal birimFiyat,
		BigDecimal tutar) {
}
