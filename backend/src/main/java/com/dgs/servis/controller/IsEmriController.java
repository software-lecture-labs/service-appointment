package com.dgs.servis.controller;

import java.net.URI;

import jakarta.validation.Valid;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.dgs.servis.dto.isemri.FaturaYaniti;
import com.dgs.servis.dto.isemri.IsEmriOlusturIstegi;
import com.dgs.servis.dto.isemri.IsEmriYaniti;
import com.dgs.servis.dto.isemri.KalemEkleIstegi;
import com.dgs.servis.service.IsEmriService;

@RestController
@RequestMapping("/api/is-emirleri")
@RequiredArgsConstructor
@Tag(name = "İş emirleri", description = "İş emri açma, parça ekleme ve kapatma (stok düşme + fatura)")
public class IsEmriController {

	private final IsEmriService isEmriService;

	@PostMapping
	@Operation(summary = "Yeni iş emri açar", description = "Araç kayıtlı olmalıdır, değilse 404 döner.")
	public ResponseEntity<IsEmriYaniti> olustur(@Valid @RequestBody IsEmriOlusturIstegi istek) {
		IsEmriYaniti olusan = isEmriService.olustur(istek);
		return ResponseEntity.created(URI.create("/api/is-emirleri/" + olusan.id())).body(olusan);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Tek bir iş emrini kalemleriyle getirir")
	public IsEmriYaniti getir(@PathVariable Long id) {
		return isEmriService.getir(id);
	}

	@PostMapping("/{id}/kalemler")
	@Operation(summary = "İş emrine parça ekler",
			description = "Stok burada düşmez ve kontrol edilmez, yalnızca iş emri kapanırken düşülür. "
					+ "İş emri kapalıysa 409 döner.")
	public IsEmriYaniti parcaEkle(@PathVariable Long id, @Valid @RequestBody KalemEkleIstegi istek) {
		return isEmriService.parcaEkle(id, istek);
	}

	@PostMapping("/{id}/kapat")
	@Operation(summary = "İş emrini kapatır ve fatura keser",
			description = "Parça stokları düşülür, fatura kesilir ve iş emri kapanır; üçü tek işlemdir. "
					+ "Bir parçanın stoğu yetersizse hiçbiri yapılmaz ve 409 döner. "
					+ "İş emri zaten kapalıysa da 409 döner.")
	public FaturaYaniti kapat(@PathVariable Long id) {
		return isEmriService.kapat(id);
	}

}
