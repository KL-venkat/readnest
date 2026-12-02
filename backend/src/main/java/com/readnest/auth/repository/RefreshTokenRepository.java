// Purpose: look up and persist refresh-token records.
package com.readnest.auth.repository;

import com.readnest.auth.entity.RefreshTokenEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshTokenEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select token
            from RefreshTokenEntity token
            where token.tokenHash = :tokenHash and token.revokedAt is null
            """)
    Optional<RefreshTokenEntity> findActiveByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
