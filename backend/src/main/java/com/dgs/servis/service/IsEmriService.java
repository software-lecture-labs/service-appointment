package com.dgs.servis.service;

import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;

public interface IsEmriService {

	IsEmriYaniti olustur(IsEmriOlusturIstegi istek);

	IsEmriYaniti getir(Long id);

	/** Parçayı iş emrine ekler. Stok burada değişmez ve kontrol edilmez; yalnızca iş emri kapanırken düşülür. */
	IsEmriYaniti parcaEkle(Long isEmriId, KalemEkleIstegi istek);

}
