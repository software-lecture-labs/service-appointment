package com.dgs.servis.service;

import com.dgs.servis.dto.isemri.FaturaYaniti;
import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;

public interface IsEmriService {

	IsEmriYaniti olustur(IsEmriOlusturIstegi istek);

	IsEmriYaniti getir(Long id);

	/** Parçayı iş emrine ekler. Stok burada değişmez ve kontrol edilmez; yalnızca iş emri kapanırken düşülür. */
	IsEmriYaniti parcaEkle(Long isEmriId, KalemEkleIstegi istek);

	/**
	 * İş emrini kapatır: kalemlerdeki parçaların stoğunu düşer, faturayı keser ve iş emrini kapalı yapar.
	 * Üçü <b>tek transaction</b>'dır: herhangi biri başarısız olursa (örn. bir parçanın stoğu yetersiz) hiçbiri
	 * kalıcı olmaz; stoklar, iş emri ve fatura işlem öncesindeki hâlinde kalır.
	 */
	FaturaYaniti kapat(Long isEmriId);

}
