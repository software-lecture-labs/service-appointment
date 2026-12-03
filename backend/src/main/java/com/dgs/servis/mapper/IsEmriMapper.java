package com.dgs.servis.mapper;

import org.springframework.stereotype.Component;

import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemYaniti;
import com.dgs.servis.entity.IsEmri;
import com.dgs.servis.entity.IsEmriKalem;

@Component
public class IsEmriMapper {

	public IsEmriYaniti toYanit(IsEmri isEmri) {
		return new IsEmriYaniti(isEmri.getId(), isEmri.getAracId(), isEmri.getAciklama(), isEmri.getDurum(),
				isEmri.getIscilikUcreti(), isEmri.parcaTutari(),
				isEmri.getKalemler().stream().map(this::toKalemYaniti).toList(),
				isEmri.getAcilisZamani(), isEmri.getKapanisZamani());
	}

	private KalemYaniti toKalemYaniti(IsEmriKalem kalem) {
		return new KalemYaniti(kalem.getParcaId(), kalem.getAdet(), kalem.getBirimFiyat(), kalem.tutar());
	}

}
