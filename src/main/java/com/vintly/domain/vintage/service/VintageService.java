package com.vintly.domain.vintage.service;

import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintageimg.entity.VintageImg;
import com.vintly.domain.vintageimg.repo.VintageImgRepository;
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
import java.util.Optional;

@Slf4j
@Service
public class VintageService {

    private final ImgService imgService;
    private final VintageRepository vintageRepository;
    private final VintageImgRepository vintageImgRepository;

    @Autowired
    public VintageService(ImgService imgService, VintageRepository vintageRepository, VintageImgRepository vintageImgRepository) {
        this.imgService = imgService;
        this.vintageRepository = vintageRepository;
        this.vintageImgRepository = vintageImgRepository;
    }

    // 빈티지 매장 전체 조회 (변경이 드문 목록이라 Redis에 캐싱, 변경 시 VintageFacade에서 evict)
    @Cacheable(cacheNames = "vintages")
    @Transactional(readOnly = true)
    public List<VintageResponse.VintageList> getVintageList() {

        // Stream.toList()는 JDK 내부의 불변 List 구현체(final class)를 반환하는데,
        // Redis 캐시 직렬화기(GenericJackson2JsonRedisSerializer)의 기본 타이핑이 최상위 값의 final 여부에 따라
        // 타입 정보를 다르게 기록/기대해 역직렬화 시 깨진다. ArrayList로 한 번 더 감싸 대칭을 맞춘다.
        return new ArrayList<>(vintageRepository.getVintageList().stream()
                .map(v -> new VintageResponse.VintageList(
                        v.vintageId(),
                        v.name(),
                        v.state(),
                        v.district(),
                        v.detailAddr(),
                        v.lat(),
                        v.lon(),
                        v.thumbnailPath()
                )).toList());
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

        return vintageRepository.findByLocation(state, district).stream()
                .map(v -> new VintageResponse.VintageList(
                        v.vintageId(),
                        v.name(),
                        v.state(),
                        v.district(),
                        v.detailAddr(),
                        v.lat(),
                        v.lon(),
                        v.thumbnailPath()
                )).toList();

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
