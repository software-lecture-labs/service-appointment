package com.dgs.servis.dto.isemri;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import com.dgs.servis.entity.IsEmri;

public record KalemEkleIstegi(

		@NotNull(message = "Parça numarası zorunludur")
		@Positive(message = "Parça numarası pozitif olmalı")
		Long parcaId,

		@NotNull(message = "Adet zorunludur")
		@Positive(message = "Adet pozitif olmalı")
		@Max(value = IsEmri.KALEM_ADEDI_UST_SINIRI, message = "Adet en fazla 1.000.000 olabilir")
		Integer adet) {
}
