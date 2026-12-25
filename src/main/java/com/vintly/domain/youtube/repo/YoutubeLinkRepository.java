package com.vintly.domain.youtube.repo;

import com.vintly.domain.youtube.dto.YoutubeLinkInfo;
import com.vintly.domain.youtube.entity.YoutubeLink;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface YoutubeLinkRepository {

    Page<YoutubeLinkInfo.YoutubeLinkSummary> findYoutubeLinkList(Pageable pageable);

    YoutubeLink save(YoutubeLink youtubeLink);

    Optional<YoutubeLink> findById(Long youtubeLinkId);

    void delete(YoutubeLink youtubeLink);

    long count();
}
