package com.pausa.api.config.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConfigHeaderJpaRepository extends JpaRepository<ConfigHeaderEntity, Long> {

    @Query("""
            SELECT h FROM ConfigHeaderEntity h
            JOIN FETCH h.configType t
            WHERE UPPER(h.code) = UPPER(:code)
            """)
    Optional<ConfigHeaderEntity> findByCodeIgnoreCase(@Param("code") String code);

    @Query("""
            SELECT h FROM ConfigHeaderEntity h
            JOIN FETCH h.configType t
            WHERE h.visible = TRUE
            ORDER BY h.id ASC
            """)
    List<ConfigHeaderEntity> findAllByVisibleTrueOrderByIdAsc();

    boolean existsByCodeIgnoreCase(String code);

    @Query("""
            SELECT CASE WHEN COUNT(h) > 0 THEN TRUE ELSE FALSE END
            FROM ConfigHeaderEntity h
            WHERE UPPER(TRIM(h.name)) = UPPER(TRIM(:name))
            """)
    boolean existsByNameIgnoreCaseTrimmed(@Param("name") String name);
}
