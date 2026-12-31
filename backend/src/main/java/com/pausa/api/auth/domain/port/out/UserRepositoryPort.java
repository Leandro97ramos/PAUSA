package com.pausa.api.auth.domain.port.out;

import com.pausa.api.auth.domain.model.UserAccount;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface UserRepositoryPort {

    Optional<UserAccount> findByUsername(String username);

    Optional<UserAccount> findByEmail(String email);

    Optional<UserAccount> findByIdAndCompanyId(Long id, Long companyId);

    List<UserAccount> findVisibleByCompanyId(Long companyId);

    List<UserAccount> findAllByCompanyId(Long companyId);

    boolean existsByUsernameIgnoreCase(String username);

    UserAccount save(UserAccount user);

    Map<Long, String> findNamesByIds(Set<Long> userIds);

    void updatePasswordHash(Long userId, String newPasswordHash);
}
