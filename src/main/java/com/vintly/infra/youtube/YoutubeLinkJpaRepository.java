package com.vintly.infra.youtube;

import com.vintly.domain.youtube.entity.YoutubeLink;
import org.springframework.data.jpa.repository.JpaRepository;

public interface YoutubeLinkJpaRepository extends JpaRepository<YoutubeLink, Long> {
}
