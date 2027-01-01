package com.vintly.domain.genre.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "vintageRegisterRequestGenre")
@Table(name = "vintage_register_request_genre", uniqueConstraints = {
        @UniqueConstraint(name = "uk_vintage_register_request_genre", columnNames = {"request_id", "genre_id"})
})
public class VintageRegisterRequestGenre extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_genre_id")
    private Long requestGenreId;

    @Comment("매장 등록 요청 ID (논리 참조)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private VintageRegisterRequest request;

    @Comment("장르 ID (논리 참조)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "genre_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Genre genre;

    public static VintageRegisterRequestGenre create(VintageRegisterRequest request, Genre genre) {
        VintageRegisterRequestGenre mapping = new VintageRegisterRequestGenre();
        mapping.request = request;
        mapping.genre = genre;
        return mapping;
    }
}
