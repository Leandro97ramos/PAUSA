package com.pausa.api.config.domain.port.out;

import java.util.Map;
import java.util.Optional;

public interface ConfigLookupPort {

    record ConfigDetailSummary(
            Long id,
            String headerCode,
            String code,
            String name,
            boolean visible,
            Map<String, Object> attribute
    ) {
    }

    Optional<String> findDetailNameById(Long detailId);

    Optional<ConfigDetailSummary> findDetailSummaryById(Long detailId);

    Optional<ConfigDetailSummary> findDetailByHeaderAndCode(String headerCode, String detailCode, Long companyId);

    boolean isGlobalDetail(Long detailId);

    boolean isOwnedByOtherCompany(Long detailId, Long companyId);

    Optional<ConfigDetailSummary> findGlobalDetailByHeaderAndCode(String headerCode, String detailCode);
}
