package com.vintly.infra.img;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * NAS 로컬 볼륨 이미지 저장소(LocalImgService) 단위 테스트.
 */
class LocalImgServiceTest {

    private static final String DOMAIN = "https://vintly.co.kr";

    // 실제 파일 시그니처(매직바이트)를 포함한 최소 더미 바이트
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00};
    private static final byte[] GIF_BYTES = "GIF89a\u0001\u0000\u0001\u0000".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_BYTES = "RIFF\u0000\u0000\u0000\u0000WEBP".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path tempRoot;

    private LocalImgService localImgService;

    @BeforeEach
    void setUp() {
        localImgService = new LocalImgService(tempRoot.toString(), DOMAIN);
    }

    @Test
    @DisplayName("정상 JPEG 이미지를 업로드하면 로컬 디렉터리에 저장되고 소문자 확장자 URL을 반환한다.")
    void uploadsImageToLocalVolumeWithLowercaseExtension() throws IOException {
        // Arrange
        MultipartFile image = new MockMultipartFile("images", "shop.JPG", "image/jpeg", JPEG_BYTES);

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(image), "vintage");

        // Assert
        assertThat(urls).hasSize(1);
        String url = urls.get(0);
        assertThat(url).startsWith(DOMAIN + "/images/vintage/").endsWith(".jpg");

        String relativeKey = url.substring((DOMAIN + "/").length());
        Path savedFile = tempRoot.resolve(relativeKey);
        assertThat(savedFile).exists();
        assertThat(Files.readAllBytes(savedFile)).isEqualTo(JPEG_BYTES);
    }

    @Test
    @DisplayName("PNG, GIF, WebP 정상 이미지도 모두 업로드된다.")
    void uploadsPngGifAndWebpImages() {
        // Arrange
        MultipartFile png = new MockMultipartFile("images", "a.png", "image/png", PNG_BYTES);
        MultipartFile gif = new MockMultipartFile("images", "b.gif", "image/gif", GIF_BYTES);
        MultipartFile webp = new MockMultipartFile("images", "c.webp", "image/webp", WEBP_BYTES);

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(png, gif, webp), "board");

        // Assert
        assertThat(urls).hasSize(3);
        assertThat(urls.get(0)).endsWith(".png");
        assertThat(urls.get(1)).endsWith(".gif");
        assertThat(urls.get(2)).endsWith(".webp");
    }

    @Test
    @DisplayName("확장자가 없는 파일명이어도 매직바이트가 정상 이미지면 안전한 확장자를 붙여 저장된다.")
    void uploadsWithoutExtensionWhenMagicBytesAreValidImage() {
        // Arrange
        MultipartFile image = new MockMultipartFile("images", "shop", "image/jpeg", JPEG_BYTES);

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(image), "board");

        // Assert
        assertThat(urls).hasSize(1);
        String relativeKey = urls.get(0).substring((DOMAIN + "/").length());
        assertThat(relativeKey).startsWith("images/board/").endsWith(".jpg");
        assertThat(tempRoot.resolve(relativeKey)).exists();
    }

    @Test
    @DisplayName("HTML/SVG/JS 등 허용되지 않은 확장자는 업로드가 거부된다.")
    void rejectsDisallowedExtensionsSuchAsHtmlAndSvg() {
        // Arrange
        MultipartFile html = new MockMultipartFile(
                "images", "evil.html", "text/html", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        MultipartFile svg = new MockMultipartFile(
                "images", "evil.svg", "image/svg+xml", "<svg onload=alert(1)/>".getBytes(StandardCharsets.UTF_8));

        // Act & Assert
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(html), "board"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(svg), "board"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("확장자만 .jpg로 위장한 스크립트 파일은 매직바이트 검증에서 거부된다.")
    void rejectsDisguisedScriptFileWithJpgExtension() {
        // Arrange
        MultipartFile fakeJpg = new MockMultipartFile(
                "images", "xss.jpg", "image/jpeg", "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8));

        // Act & Assert
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(fakeJpg), "board"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("비어 있는 0바이트 파일은 업로드가 거부된다.")
    void rejectsEmptyMultipartFile() {
        // Arrange
        MultipartFile empty = new MockMultipartFile("images", "empty.jpg", "image/jpeg", new byte[0]);

        // Act & Assert
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(empty), "board"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("도메인 끝에 슬래시가 포함되어 있어도 반환 URL에 이중 슬래시가 생기지 않는다.")
    void stripsTrailingSlashFromDomain() {
        // Arrange
        LocalImgService serviceWithSlash = new LocalImgService(tempRoot.toString(), DOMAIN + "/");
        MultipartFile image = new MockMultipartFile("images", "photo.png", "image/png", PNG_BYTES);

        // Act
        List<String> urls = serviceWithSlash.uploadImgList(List.of(image), "board");

        // Assert
        assertThat(urls.get(0))
                .startsWith(DOMAIN + "/images/board/")
                .doesNotContain("vintly.co.kr//images");
    }

    @Test
    @DisplayName("업로드 경로(path)에 경로 탈출(..) 문자가 포함되면 예외가 발생한다.")
    void rejectsPathTraversalOnUpload() {
        // Arrange
        MultipartFile image = new MockMultipartFile("images", "a.jpg", "image/jpeg", JPEG_BYTES);

        // Act & Assert
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(image), "../../etc"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("업로드 이미지 목록이 null이거나 비어 있으면 예외 없이 빈 목록을 반환한다.")
    void returnsEmptyListWhenUploadImagesNullOrEmpty() {
        // Arrange & Act & Assert
        assertThat(localImgService.uploadImgList(null, "vintage")).isEmpty();
        assertThat(localImgService.uploadImgList(List.of(), "vintage")).isEmpty();
    }

    @Test
    @DisplayName("삭제 요청 시 실제 로컬 파일이 제거된다.")
    void deletesUploadedImagesFromLocalVolume() {
        // Arrange
        MultipartFile img1 = new MockMultipartFile("images", "a.jpg", "image/jpeg", JPEG_BYTES);
        MultipartFile img2 = new MockMultipartFile("images", "b.png", "image/png", PNG_BYTES);
        List<String> urls = localImgService.uploadImgList(List.of(img1, img2), "vintage");
        Path file1 = tempRoot.resolve(urls.get(0).substring((DOMAIN + "/").length()));
        Path file2 = tempRoot.resolve(urls.get(1).substring((DOMAIN + "/").length()));
        assertThat(file1).exists();
        assertThat(file2).exists();

        // Act
        localImgService.deleteImgList(urls);

        // Assert
        assertThat(file1).doesNotExist();
        assertThat(file2).doesNotExist();
    }

    @Test
    @DisplayName("삭제 URL에 경로 탈출(..)이나 다른 도메인이 들어와도 루트 밖 파일은 절대 지우지 않는다.")
    void ignoresTraversalAndForeignUrlsOnDelete() throws IOException {
        // Arrange
        Path uploadRoot = tempRoot.resolve("uploads");
        Files.createDirectories(uploadRoot);
        Path outsideFile = tempRoot.resolve("secret.txt");
        Files.writeString(outsideFile, "do-not-delete");

        LocalImgService scopedService = new LocalImgService(uploadRoot.toString(), DOMAIN);
        List<String> maliciousUrls = List.of(
                DOMAIN + "/../secret.txt",
                "https://other-domain.com/images/vintage/a.jpg"
        );

        // Act
        scopedService.deleteImgList(maliciousUrls);

        // Assert
        assertThat(outsideFile).exists();
    }

    @Test
    @DisplayName("삭제 목록이 null이거나 비어 있어도 예외 없이 통과한다.")
    void handlesNullOrEmptyDeleteListSafely() {
        // Arrange & Act & Assert
        localImgService.deleteImgList(null);
        localImgService.deleteImgList(List.of());
    }
}
