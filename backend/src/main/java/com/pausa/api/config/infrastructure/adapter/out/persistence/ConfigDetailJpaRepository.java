package com.pausa.api.config.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ConfigDetailJpaRepository extends JpaRepository<ConfigDetailEntity, Long> {

    @Query("""
            SELECT d FROM ConfigDetailEntity d
            JOIN FETCH d.header h
            WHERE d.configHeaderId = :headerId
              AND (d.companyId IS NULL OR d.companyId = :companyId)
              AND (:includeHidden = TRUE OR d.visible = TRUE)
            ORDER BY d.id ASC
            """)
    List<ConfigDetailEntity> findCatalogueItems(
            @Param("headerId") Long headerId,
            @Param("companyId") Long companyId,
            @Param("includeHidden") boolean includeHidden
    );

    @Query("""
            SELECT CASE WHEN COUNT(d) > 0 THEN TRUE ELSE FALSE END
            FROM ConfigDetailEntity d
            WHERE d.configHeaderId = :headerId
              AND UPPER(d.code) = UPPER(:code)
              AND d.companyId = :companyId
              AND d.id <> :excludeId
            """)
    boolean existsByHeaderAndCodeForCompany(
            @Param("headerId") Long headerId,
            @Param("companyId") Long companyId,
            @Param("code") String code,
            @Param("excludeId") Long excludeId
    );

    @Query("""
            SELECT CASE WHEN COUNT(d) > 0 THEN TRUE ELSE FALSE END
            FROM ConfigDetailEntity d
            WHERE d.configHeaderId = :headerId
              AND UPPER(d.code) = UPPER(:code)
              AND d.companyId IS NULL
              AND d.id <> :excludeId
            """)
    boolean existsGlobalByHeaderAndCode(
            @Param("headerId") Long headerId,
            @Param("code") String code,
            @Param("excludeId") Long excludeId
    );

    @Query("""
            SELECT CASE WHEN COUNT(d) > 0 THEN TRUE ELSE FALSE END
            FROM ConfigDetailEntity d
            WHERE d.configHeaderId = :headerId
              AND UPPER(TRIM(d.name)) = UPPER(TRIM(:name))
              AND (d.companyId IS NULL OR d.companyId = :companyId)
              AND d.id <> :excludeId
            """)
    boolean existsByHeaderAndNameForCompany(
            @Param("headerId") Long headerId,
            @Param("companyId") Long companyId,
            @Param("name") String name,
            @Param("excludeId") Long excludeId
    );

    @Query("""
            SELECT CASE WHEN COUNT(d) > 0 THEN TRUE ELSE FALSE END
            FROM ConfigDetailEntity d
            WHERE d.configHeaderId = :headerId
              AND UPPER(TRIM(d.name)) = UPPER(TRIM(:name))
              AND d.companyId IS NULL
              AND d.id <> :excludeId
            """)
    boolean existsGlobalByHeaderAndName(
            @Param("headerId") Long headerId,
            @Param("name") String name,
            @Param("excludeId") Long excludeId
    );
}
