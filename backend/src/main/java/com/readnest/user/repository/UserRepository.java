// Purpose: provide user lookup and persistence operations.
package com.readnest.user.repository;

import com.readnest.user.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.readnest.common.security.Role;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<UserEntity, UUID> {
    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            select user from UserEntity user
            where (:role is null or user.role = :role)
              and (:enabled is null or user.enabled = :enabled)
              and (:search is null
                   or lower(user.email) like lower(concat('%', :search, '%'))
                   or lower(user.displayName) like lower(concat('%', :search, '%')))
            """)
    Page<UserEntity> searchAdminUsers(
            @Param("role") Role role,
            @Param("enabled") Boolean enabled,
            @Param("search") String search,
            Pageable pageable
    );
}
