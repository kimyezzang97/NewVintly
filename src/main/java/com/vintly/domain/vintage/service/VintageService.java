package com.vintly.domain.vintage.service;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintageimg.entity.VintageImg;
import com.vintly.domain.vintageimg.repo.VintageImgRepository;
import com.vintly.interfaces.genre.GenreResponse;
import com.vintly.interfaces.vintage.VintageException;
import com.vintly.interfaces.vintage.VintageRequest;
import com.vintly.interfaces.vintage.VintageResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
public class VintageService {

    private final ImgService imgService;
    private final VintageRepository vintageRepository;
    private final VintageImgRepository vintageImgRepository;
    private final GenreService genreService;

    @Autowired
    public VintageService(ImgService imgService, VintageRepository vintageRepository,
                          VintageImgRepository vintageImgRepository, GenreService genreService) {
        this.imgService = imgService;
        this.vintageRepository = vintageRepository;
        this.vintageImgRepository = vintageImgRepository;
        this.genreService = genreService;
    }

    // 빈티지 매장 전체 조회 (변경이 드문 목록이라 Redis에 캐싱, 변경 시 VintageFacade/GenreService에서 evict)
    @Cacheable(cacheNames = GenreService.VINTAGE_LIST_CACHE)
    @Transactional(readOnly = true)
    public List<VintageResponse.VintageList> getVintageList() {
        List<VintageInfo.Vintage> rows = vintageRepository.getVintageList();
        return toVintageListResponses(rows);
    }

    // 빈티지 기본 정보 조회
    public Optional<Vintage> findBasicInfoById(Long vintageId) {
        return vintageRepository.findBasicInfoById(vintageId);
    }

    // 빈티지 매장 기본 정보 등록
    public Vintage createVintage(VintageRequest.CreateVintage createVintage){
        Vintage vintage = Vintage.create(
                createVintage.name(),
                createVintage.state(),
                createVintage.district(),
                createVintage.detailAddr(),
                createVintage.lat(),
                createVintage.lon(),
                null, // 나중에 대표 이미지 ID 세팅
                createVintage.instagram()
        );

        return vintageRepository.save(vintage);
    }

    public void delete(Vintage vintage){
        vintageRepository.delete(vintage);
    }

    @Transactional(readOnly = true)
    public List<VintageResponse.VintageList> findByLocation(String state, String district) {
        List<VintageInfo.Vintage> rows = vintageRepository.findByLocation(state, district);
        return toVintageListResponses(rows);
    }

    private List<VintageResponse.VintageList> toVintageListResponses(List<VintageInfo.Vintage> rows) {
        List<Long> ids = rows.stream().map(VintageInfo.Vintage::vintageId).toList();
        Map<Long, List<GenreInfo.Item>> genresByVintage = genreService.findGenresByVintageIds(ids);

        // Stream.toList()는 JDK 내부 불변 List(final class)를 반환해 Redis GenericJackson2JsonRedisSerializer
        // 기본 타이핑에서 역직렬화 오류가 날 수 있으므로 외부/내부 모두 ArrayList로 감싼다.
        List<VintageResponse.VintageList> result = new ArrayList<>(rows.size());
        for (VintageInfo.Vintage v : rows) {
            List<GenreResponse.Item> genreItems = new ArrayList<>(
                    genresByVintage.getOrDefault(v.vintageId(), List.of()).stream()
                            .map(GenreResponse.Item::from)
                            .toList()
            );
            result.add(new VintageResponse.VintageList(
                    v.vintageId(),
                    v.name(),
                    v.state(),
                    v.district(),
                    v.detailAddr(),
                    v.lat(),
                    v.lon(),
                    v.thumbnailPath(),
                    genreItems
            ));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Page<VintageInfo.AdminSummary> findAdminVintages(
            String keyword,
            String state,
            String district,
            Pageable pageable
    ) {
        return vintageRepository.findAdminVintages(keyword, state, district, pageable);
    }

    @Transactional(readOnly = true)
    public List<String> findDistinctStates() {
        return vintageRepository.findDistinctStates();
    }

    @Transactional(readOnly = true)
    public long countAll() {
        return vintageRepository.count();
    }
}
