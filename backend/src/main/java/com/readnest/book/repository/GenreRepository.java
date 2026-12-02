// Purpose: look up genres used to categorize book works.
package com.readnest.book.repository;

import com.readnest.book.entity.GenreEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GenreRepository extends JpaRepository<GenreEntity, UUID> {
    Optional<GenreEntity> findByCode(String code);

    List<GenreEntity> findAllByCodeIn(Iterable<String> codes);
}
