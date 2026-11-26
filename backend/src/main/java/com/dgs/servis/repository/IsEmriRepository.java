package com.dgs.servis.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.dgs.servis.entity.IsEmri;

public interface IsEmriRepository extends JpaRepository<IsEmri, Long> {

	/** Satırı {@code SELECT ... FOR UPDATE} ile okur; transaction bitene kadar başkası aynı iş emrini değiştiremez. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from IsEmri i where i.id = :id")
	Optional<IsEmri> kilitleyerekGetir(@Param("id") Long id);

}
