package com.vintly.infra.genre;

import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.repo.GenreRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 최초 기동 시 장르 테이블이 비어 있으면 기본 17개 장르를 자동 시드한다.
 * (관리자가 이후 자유롭게 추가/수정/삭제할 수 있도록 count() == 0 일 때만 1회 실행)
 */
@Slf4j
@Component
@Profile("!test")
@RequiredArgsConstructor
public class GenreDataInitializer implements ApplicationRunner {

    public static final List<String> DEFAULT_GENRES = List.of(
            "아메카지",
            "워크웨어",
            "밀리터리",
            "아웃도어",
            "스트리트",
            "디자이너",
            "아메리카",
            "유럽",
            "일본",
            "러블리",
            "보헤미안",
            "서브컬처",
            "레트로",
            "스포츠",
            "바이커",
            "리메이크",
            "잡화"
    );

    private final GenreRepository genreRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        if (genreRepository.count() > 0) {
            return;
        }
        for (int i = 0; i < DEFAULT_GENRES.size(); i++) {
            genreRepository.save(Genre.create(DEFAULT_GENRES.get(i), i + 1));
        }
        log.info("기본 빈티지 샵 장르 {}종 시드 완료", DEFAULT_GENRES.size());
    }
}
