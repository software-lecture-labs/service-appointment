package com.dgs.servis.dto.isemri;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record IsEmriOlusturIstegi(

		@NotNull(message = "Araç numarası zorunludur")
		@Positive(message = "Araç numarası pozitif olmalı")
		Long aracId,

		@NotBlank(message = "İş emri açıklaması zorunludur")
		@Size(max = 500, message = "İş emri açıklaması en fazla 500 karakter olabilir")
		String aciklama,

		@NotNull(message = "İşçilik ücreti zorunludur")
		@DecimalMin(value = "0.00", message = "İşçilik ücreti negatif olamaz")
		@Digits(integer = 10, fraction = 2, message = "İşçilik ücreti en fazla 2 ondalık basamak içerebilir")
		BigDecimal iscilikUcreti) {
}
