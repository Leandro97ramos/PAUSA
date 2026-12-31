package com.pausa.api.auth.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByUsernameIgnoreCase(String username);

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    Optional<UserEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<UserEntity> findAllByCompanyIdAndVisibleTrueOrderByNombreAsc(Long companyId);

    List<UserEntity> findAllByCompanyIdOrderByNombreAsc(Long companyId);

    boolean existsByUsernameIgnoreCase(String username);
}
