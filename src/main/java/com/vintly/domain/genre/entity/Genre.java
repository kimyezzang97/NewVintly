package com.vintly.domain.genre.entity;

import com.vintly.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "genre")
@Table(name = "genre", uniqueConstraints = {
        @UniqueConstraint(name = "uk_genre_name", columnNames = {"name"})
})
public class Genre extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "genre_id")
    private Long genreId;

    @Comment("장르명")
    @Column(name = "name", nullable = false, length = 30)
    private String name;

    @Comment("노출 순서")
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public static Genre create(String name, int sortOrder) {
        Genre genre = new Genre();
        genre.name = normalizeName(name);
        genre.sortOrder = Math.max(0, sortOrder);
        return genre;
    }

    public void update(String name, int sortOrder) {
        this.name = normalizeName(name);
        this.sortOrder = Math.max(0, sortOrder);
    }

    public static String normalizeName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("장르명을 입력해주세요.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > 30) {
            throw new IllegalArgumentException("장르명은 30자 이하로 입력해주세요.");
        }
        return trimmed;
    }
}
