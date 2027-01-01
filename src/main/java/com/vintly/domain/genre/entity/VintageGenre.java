package com.vintly.domain.genre.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.vintage.entity.Vintage;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "vintageGenre")
@Table(name = "vintage_genre", uniqueConstraints = {
        @UniqueConstraint(name = "uk_vintage_genre", columnNames = {"vintage_id", "genre_id"})
})
public class VintageGenre extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vintage_genre_id")
    private Long vintageGenreId;

    @Comment("빈티지 매장 ID (논리 참조)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vintage_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Vintage vintage;

    @Comment("장르 ID (논리 참조)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "genre_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Genre genre;

    public static VintageGenre create(Vintage vintage, Genre genre) {
        VintageGenre mapping = new VintageGenre();
        mapping.vintage = vintage;
        mapping.genre = genre;
        return mapping;
    }
}
