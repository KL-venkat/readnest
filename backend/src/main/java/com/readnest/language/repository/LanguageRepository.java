// Purpose: provide persistence access to supported languages.
package com.readnest.language.repository;

import com.readnest.language.entity.LanguageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LanguageRepository extends JpaRepository<LanguageEntity, String> {
    boolean existsByCodeAndEnabledTrue(String code);

    Optional<LanguageEntity> findByCodeAndEnabledTrue(String code);
}
