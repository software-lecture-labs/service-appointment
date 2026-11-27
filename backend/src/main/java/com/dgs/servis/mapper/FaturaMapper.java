package com.dgs.servis.mapper;

import org.springframework.stereotype.Component;

import com.dgs.servis.dto.isemri.FaturaYaniti;
import com.dgs.servis.entity.Fatura;

@Component
public class FaturaMapper {

	public FaturaYaniti toYanit(Fatura fatura) {
		return new FaturaYaniti(fatura.getId(), fatura.getIsEmriId(), fatura.getFaturaNo(), fatura.getParcaTutari(),
				fatura.getIscilikTutari(), fatura.getToplamTutar(), fatura.getKesimZamani());
	}

}
