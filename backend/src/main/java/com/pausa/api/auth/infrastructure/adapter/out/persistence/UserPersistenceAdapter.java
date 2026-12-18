package com.pausa.api.auth.infrastructure.adapter.out.persistence;

import com.pausa.api.auth.domain.model.UserAccount;
import com.pausa.api.auth.domain.port.out.UserRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class UserPersistenceAdapter implements UserRepositoryPort {

    private final UserJpaRepository userJpaRepository;

    public UserPersistenceAdapter(UserJpaRepository userJpaRepository) {
        this.userJpaRepository = userJpaRepository;
    }

    @Override
    public Optional<UserAccount> findByUsername(String username) {
        return userJpaRepository.findByUsernameIgnoreCase(username).map(this::toDomain);
    }

    @Override
    public Optional<UserAccount> findByIdAndCompanyId(Long id, Long companyId) {
        return userJpaRepository.findByIdAndCompanyId(id, companyId).map(this::toDomain);
    }

    @Override
    public List<UserAccount> findVisibleByCompanyId(Long companyId) {
        return userJpaRepository.findAllByCompanyIdAndVisibleTrueOrderByNombreAsc(companyId).stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public Map<Long, String> findNamesByIds(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        return userJpaRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(UserEntity::getId, UserEntity::getNombre));
    }

    @Override
    public void updatePasswordHash(Long userId, String newPasswordHash) {
        userJpaRepository.findById(userId).ifPresent(entity -> {
            entity.setPasswordHash(newPasswordHash);
            entity.setUpdatedAt(Instant.now());
            userJpaRepository.save(entity);
        });
    }

    private UserAccount toDomain(UserEntity e) {
        return new UserAccount(
                e.getId(),
                e.getCompanyId(),
                e.getNombre(),
                e.getUsername(),
                e.getEmail(),
                e.getPasswordHash(),
                e.getPinRapidoHash(),
                e.getRol(),
                e.isVisible()
        );
    }
}
