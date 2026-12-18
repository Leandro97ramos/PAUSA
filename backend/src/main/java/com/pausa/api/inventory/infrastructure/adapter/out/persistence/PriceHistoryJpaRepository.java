package com.pausa.api.inventory.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PriceHistoryJpaRepository extends JpaRepository<PriceHistoryEntity, Long> {

    List<PriceHistoryEntity> findAllByProductoIdOrderByFechaCambioDesc(Long productoId);
}
