// Purpose: map an enabled user-interface and book language.
package com.readnest.language.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "language")
@Getter
@Setter
@NoArgsConstructor
public class LanguageEntity {
    @Id
    @Column(length = 10)
    private String code;

    @Column(name = "name_native", nullable = false, length = 100)
    private String nameNative;

    @Column(name = "name_english", nullable = false, length = 100)
    private String nameEnglish;

    @Column(nullable = false, length = 3)
    private String direction;

    @Column(nullable = false)
    private boolean enabled;
}
