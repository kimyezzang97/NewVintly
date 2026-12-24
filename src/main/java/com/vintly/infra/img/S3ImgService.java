package com.vintly.infra.img;

import com.vintly.domain.img.service.ImgService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "s3", matchIfMissing = true)
public class S3ImgService implements ImgService {

    private final S3Client s3Client;

    @Deprecated
    public S3ImgService(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    @Value("${cloud.aws.s3.bucket}")
    private String bucket; // S3 버킷 이름

    @Value("${cloud.aws.s3.domain}") // ex) https://{bucket}.s3.amazonaws.com
    private String s3Domain;

    @Override
    public List<String> uploadImgList(List<MultipartFile> images, String path) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }

        List<ImageFileValidator.ValidatedImage> validatedList = images.stream()
                .map(ImageFileValidator::validate)
                .toList();

        List<String> uploadedUrls = new ArrayList<>(images.size());
        try {
            for (int i = 0; i < images.size(); i++) {
                uploadedUrls.add(uploadSingleImage(images.get(i), validatedList.get(i), path));
            }
            return uploadedUrls;
        } catch (RuntimeException e) {
            if (!uploadedUrls.isEmpty()) {
                deleteImgList(uploadedUrls);
            }
            throw e;
        }
    }

    private String uploadSingleImage(MultipartFile image, ImageFileValidator.ValidatedImage validated, String path) {
        String fileName = buildFileName(path, validated.extension());

        try {
            // 클라이언트가 보낸 MIME 대신 매직바이트로 검증된 안전한 Content-Type을 저장한다.
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(bucket)
                            .key(fileName)
                            .contentType(validated.contentType())
                            .build(),
                    RequestBody.fromBytes(image.getBytes())
            );

            return normalizedDomain() + "/" + fileName;

        } catch (Exception e) {
            log.error("S3 이미지 업로드 실패 - bucket: {}, key: {}", bucket, fileName, e);
            throw new RuntimeException("S3 이미지 업로드 중 오류가 발생했습니다.", e);
        }
    }

    private String buildFileName(String path, String extension) {
        String now = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_"));
        return String.format("images/%s/%s%s%s",
                path,
                now,
                UUID.randomUUID().toString().substring(0, 8),
                extension);
    }

    @Override
    public void deleteImgList(List<String> imgList) {
        if (imgList == null || imgList.isEmpty()) {
            return;
        }
        String domainPrefix = normalizedDomain() + "/";
        for (String fullUrl : imgList) {
            if (fullUrl == null || !fullUrl.startsWith(domainPrefix)) {
                log.warn("S3 도메인과 일치하지 않는 이미지 삭제 요청 무시: {}", fullUrl);
                continue;
            }
            try {
                String key = fullUrl.substring(domainPrefix.length());
                s3Client.deleteObject(builder -> builder
                        .bucket(bucket)
                        .key(key)
                        .build());
            } catch (Exception e) {
                log.error("S3 이미지 삭제 실패: {}", fullUrl, e);
            }
        }
    }

    private String normalizedDomain() {
        if (s3Domain == null) {
            return "";
        }
        int end = s3Domain.length();
        while (end > 0 && s3Domain.charAt(end - 1) == '/') {
            end--;
        }
        return s3Domain.substring(0, end);
    }
}
