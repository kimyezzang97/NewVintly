package com.vintly.infra.youtube;

import com.vintly.domain.youtube.dto.YoutubeLinkInfo;
import com.vintly.domain.youtube.entity.YoutubeLink;
import com.vintly.domain.youtube.repo.YoutubeLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class YoutubeLinkRepositoryImpl implements YoutubeLinkRepository {

    private final YoutubeLinkJpaRepository youtubeLinkJpaRepository;
    private final YoutubeLinkQueryDslRepository youtubeLinkQueryDslRepository;

    @Override
    public Page<YoutubeLinkInfo.YoutubeLinkSummary> findYoutubeLinkList(Pageable pageable) {
        return youtubeLinkQueryDslRepository.findYoutubeLinkList(pageable);
    }

    @Override
    public YoutubeLink save(YoutubeLink youtubeLink) {
        return youtubeLinkJpaRepository.save(youtubeLink);
    }

    @Override
    public Optional<YoutubeLink> findById(Long youtubeLinkId) {
        return youtubeLinkJpaRepository.findById(youtubeLinkId);
    }

    @Override
    public void delete(YoutubeLink youtubeLink) {
        youtubeLinkJpaRepository.delete(youtubeLink);
    }

    @Override
    public long count() {
        return youtubeLinkJpaRepository.count();
    }
}
