package com.vintly.domain.youtube.service;

import com.vintly.domain.youtube.dto.YoutubeLinkInfo;
import com.vintly.domain.youtube.entity.YoutubeLink;
import com.vintly.domain.youtube.repo.YoutubeLinkRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class YoutubeLinkService {

    private final YoutubeLinkRepository youtubeLinkRepository;

    @Transactional(readOnly = true)
    public Page<YoutubeLinkInfo.YoutubeLinkSummary> getYoutubeLinkList(Pageable pageable) {
        return youtubeLinkRepository.findYoutubeLinkList(pageable);
    }

    @Transactional(readOnly = true)
    public YoutubeLink findById(Long youtubeLinkId) {
        return youtubeLinkRepository.findById(youtubeLinkId)
                .orElseThrow(() -> new EntityNotFoundException("해당 유튜브 링크를 찾을 수 없습니다."));
    }

    @Transactional(rollbackFor = Exception.class)
    public YoutubeLink create(String url, String title, String description, boolean isAd) {
        return youtubeLinkRepository.save(YoutubeLink.create(url, title, description, isAd));
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long youtubeLinkId, String url, String title, String description, boolean isAd) {
        YoutubeLink link = findById(youtubeLinkId);
        link.update(url, title, description, isAd);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long youtubeLinkId) {
        YoutubeLink link = findById(youtubeLinkId);
        youtubeLinkRepository.delete(link);
    }
}
