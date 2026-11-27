package com.dgs.servis.repository;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.dgs.servis.entity.Parca;

/** Listeleme için JpaRepository'nin hazır {@code findAll(Pageable)} metodu kullanılır (sayfalı). */
public interface ParcaRepository extends JpaRepository<Parca, Long> {

	boolean existsByKod(String kod);

	/**
	 * Parçaları {@code SELECT ... FOR UPDATE} ile okur; transaction bitene kadar başkası bu parçaların stoğunu
	 * değiştiremez. Satırlar her zaman <b>id sırasıyla</b> kilitlenir: iki işlem aynı parçaları ters sırada
	 * isteseler bile aynı sırayla kilitledikleri için birbirini sonsuza kadar bekleyemez (deadlock olmaz).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Parca p where p.id in :idler order by p.id")
	List<Parca> kilitleyerekGetirHepsi(@Param("idler") Collection<Long> idler);

}
