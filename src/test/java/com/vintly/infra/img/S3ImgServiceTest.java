package com.vintly.infra.img;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

/**
 * S3 이미지 키 생성 및 업로드 파일 보안 검증 테스트.
 */
@ExtendWith(MockitoExtension.class)
class S3ImgServiceTest {

    private static final String BUCKET = "test-bucket";
    private static final String DOMAIN = "https://cdn.test";
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};

    @Mock
    private S3Client s3Client;

    private S3ImgService s3ImgService;

    @BeforeEach
    void setUp() {
        s3ImgService = new S3ImgService(s3Client);
        ReflectionTestUtils.setField(s3ImgService, "bucket", BUCKET);
        ReflectionTestUtils.setField(s3ImgService, "s3Domain", DOMAIN);
    }

    @Test
    @DisplayName("원본 파일명의 확장자가 S3 키와 반환 URL에 유지된다. 대문자는 소문자로 통일한다.")
    void keepsExtensionInS3Key() {
        // Arrange
        MultipartFile image = new MockMultipartFile(
                "images", "shop.JPG", "image/jpeg", JPEG_BYTES);

        // Act
        List<String> urls = s3ImgService.uploadImgList(List.of(image), "vintage");

        // Assert
        assertThat(capturedKey()).startsWith("images/vintage/").endsWith(".jpg");
        assertThat(urls.get(0)).startsWith(DOMAIN + "/images/vintage/").endsWith(".jpg");
    }

    @Test
    @DisplayName("확장자가 없는 파일명이어도 정상 이미지 매직바이트면 감지된 확장자로 안전하게 업로드된다.")
    void uploadsWithoutExtensionWhenFilenameHasNoDot() {
        // Arrange
        MultipartFile image = new MockMultipartFile(
                "images", "shop", "image/jpeg", JPEG_BYTES);

        // Act
        List<String> urls = s3ImgService.uploadImgList(List.of(image), "vintage");

        // Assert
        assertThat(capturedKey()).startsWith("images/vintage/").endsWith(".jpg");
        assertThat(urls).hasSize(1);
    }

    @Test
    @DisplayName("허용되지 않은 확장자나 HTML/SVG 업로드는 거부된다.")
    void rejectsSuspiciousOrDisallowedFile() {
        // Arrange
        MultipartFile html = new MockMultipartFile(
                "images", "evil.html", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        MultipartFile pathBypass = new MockMultipartFile(
                "images", "shop.jpg/../../etc/passwd", "image/jpeg", JPEG_BYTES);

        // Act & Assert
        assertThatThrownBy(() -> s3ImgService.uploadImgList(List.of(html), "vintage"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> s3ImgService.uploadImgList(List.of(pathBypass), "vintage"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private String capturedKey() {
        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(captor.capture(), any(RequestBody.class));
        return captor.getValue().key();
    }
}
