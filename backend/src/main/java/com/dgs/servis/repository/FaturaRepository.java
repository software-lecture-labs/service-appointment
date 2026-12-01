package com.dgs.servis.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.dgs.servis.entity.Fatura;

public interface FaturaRepository extends JpaRepository<Fatura, Long> {

	Optional<Fatura> findByIsEmriId(Long isEmriId);

	/** Fatura numarası için veritabanı sırasından bir sonraki sayıyı alır (V301). */
	@Query(value = "select nextval('fatura_no_seq')", nativeQuery = true)
	long sonrakiFaturaSayisi();

}
