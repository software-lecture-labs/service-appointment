package com.dgs.servis.exception;

import org.springframework.http.HttpStatus;

/** Kapanmış veya iptal edilmiş bir iş emri üzerinde değişiklik yapılmak istendiğinde fırlatılır. */
public class IsEmriDurumuUygunDegilException extends UygulamaException {

	public IsEmriDurumuUygunDegilException(Long isEmriId, String durum, String islem) {
		super(HttpStatus.CONFLICT, "ISEMRI_DURUMU_UYGUN_DEGIL",
				"%d numaralı iş emri %s durumunda, %s".formatted(isEmriId, durum, islem));
	}

}
