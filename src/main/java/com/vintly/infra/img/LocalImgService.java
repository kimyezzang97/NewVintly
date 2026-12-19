package com.vintly.infra.img;

import com.vintly.domain.img.service.ImgService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * NAS 로컬 볼륨 + Nginx 정적 서빙 기반 이미지 저장소 구현체.
 *
 * <p>기존 S3ImgService와 동일한 키 포맷({@code images/{path}/{yyyyMMdd_HHmmss_}{uuid8}{ext}})을 유지해
 * S3에서 동기화한 기존 이미지 파일 및 DB URL 구조와 100% 호환된다.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "local")
public class LocalImgService implements ImgService {

    private static final Pattern EXTENSION_PATTERN = Pattern.compile("^\\.[a-z0-9]{1,10}$");
    private static final Pattern SAFE_PATH_SEGMENT = Pattern.compile("^[a-zA-Z0-9_-]+$");
    private static final DateTimeFormatter FILE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_");

    private final Path rootPath;
    private final String domain;

    public LocalImgService(
            @Value("${storage.local.root-dir}") String rootDir,
            @Value("${storage.local.domain}") String domain
    ) {
        this.rootPath = Paths.get(rootDir).toAbsolutePath().normalize();
        this.domain = stripTrailingSlashes(domain);
    }

    @Override
    public List<String> uploadImgList(List<MultipartFile> images, String path) {
        validatePathSegment(path);
        return images.stream()
                .map(image -> uploadSingleImage(image, path))
                .toList();
    }

    @Override
    public void deleteImgList(List<String> imgList) {
        if (imgList == null || imgList.isEmpty()) {
            return;
        }

        String domainPrefix = domain + "/";
        for (String fullUrl : imgList) {
            if (fullUrl == null || !fullUrl.startsWith(domainPrefix)) {
                log.warn("로컬 스토리지 도메인과 일치하지 않는 이미지 삭제 요청 무시: {}", fullUrl);
                continue;
            }

            String relativeKey = fullUrl.substring(domainPrefix.length());
            deleteSingleFile(relativeKey, fullUrl);
        }
    }

    private String uploadSingleImage(MultipartFile image, String path) {
        String extension = extractExtension(image.getOriginalFilename());
        String relativeKey = buildFileName(path, extension);
        Path targetPath = resolveSafePath(relativeKey);

        try {
            Path parentDir = targetPath.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }
            try (InputStream inputStream = image.getInputStream()) {
                Files.copy(inputStream, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
            return domain + "/" + relativeKey;
        } catch (IOException e) {
            log.error("로컬 이미지 업로드 실패 - root: {}, key: {}", rootPath, relativeKey, e);
            throw new RuntimeException("로컬 이미지 업로드 중 오류가 발생했습니다.", e);
        }
    }

    private void deleteSingleFile(String relativeKey, String fullUrl) {
        try {
            Path targetPath = resolveSafePath(relativeKey);
            Files.deleteIfExists(targetPath);
        } catch (IllegalArgumentException e) {
            log.warn("경로 탈출 의심 이미지 삭제 요청 차단: {}", fullUrl);
        } catch (IOException e) {
            log.error("로컬 이미지 삭제 실패: {}", fullUrl, e);
        }
    }

    private Path resolveSafePath(String relativeKey) {
        Path resolved = rootPath.resolve(relativeKey).normalize();
        if (!resolved.startsWith(rootPath) || resolved.equals(rootPath)) {
            throw new IllegalArgumentException("허용되지 않은 파일 경로입니다: " + relativeKey);
        }
        return resolved;
    }

    private void validatePathSegment(String path) {
        if (path == null || !SAFE_PATH_SEGMENT.matcher(path).matches()) {
            throw new IllegalArgumentException("허용되지 않은 업로드 디렉터리 경로입니다: " + path);
        }
    }

    private String extractExtension(String originalFilename) {
        return Optional.ofNullable(originalFilename)
                .map(name -> {
                    int dotIndex = name.lastIndexOf('.');
                    if (dotIndex < 0 || dotIndex == name.length() - 1) {
                        return "";
                    }
                    String ext = name.substring(dotIndex).toLowerCase();
                    return EXTENSION_PATTERN.matcher(ext).matches() ? ext : "";
                })
                .orElse("");
    }

    private String buildFileName(String path, String extension) {
        String now = LocalDateTime.now().format(FILE_TIME_FORMAT);
        String randomSuffix = UUID.randomUUID().toString().substring(0, 8);
        return String.format("images/%s/%s%s%s", path, now, randomSuffix, extension);
    }

    private String stripTrailingSlashes(String value) {
        if (value == null) {
            return "";
        }
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }
}
