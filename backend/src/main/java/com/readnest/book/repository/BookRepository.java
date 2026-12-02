// Purpose: persist language-neutral book works.
package com.readnest.book.repository;

import com.readnest.book.entity.BookEntity;
import com.readnest.book.dto.EditionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface BookRepository extends JpaRepository<BookEntity, UUID> {
    @Query("""
            select book from BookEntity book
            where (:status is null or exists (
                select edition.id from BookEditionEntity edition
                where edition.bookId = book.id and edition.status = :status
            ))
              and (:languageCode is null or exists (
                select edition.id from BookEditionEntity edition
                where edition.bookId = book.id and edition.languageCode = :languageCode
            ))
            """)
    Page<BookEntity> findAdminBooks(
            @Param("status") String status,
            @Param("languageCode") String languageCode,
            Pageable pageable
    );
}
