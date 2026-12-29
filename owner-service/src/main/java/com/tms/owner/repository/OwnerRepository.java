package com.tms.owner.repository;

import com.tms.owner.entity.Owner;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OwnerRepository extends JpaRepository<Owner, Long> {

    boolean existsByOwnerCode(String ownerCode);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByPhone(String phone);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("""
            SELECT o FROM Owner o
            WHERE LOWER(o.ownerName) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(o.email) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
               OR LOWER(o.phone) LIKE LOWER(CONCAT('%', :keyword, '%')) ESCAPE '\\'
            """)
    Page<Owner> searchOwners(@Param("keyword") String keyword, Pageable pageable);
}
