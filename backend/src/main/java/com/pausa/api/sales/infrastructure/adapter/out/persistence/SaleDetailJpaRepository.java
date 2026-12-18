package com.pausa.api.sales.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleDetailJpaRepository extends JpaRepository<SaleDetailEntity, Long> {
}
