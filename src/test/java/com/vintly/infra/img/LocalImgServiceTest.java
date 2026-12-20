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

    @TempDir
    Path tempRoot;

    private LocalImgService localImgService;

    @BeforeEach
    void setUp() {
        localImgService = new LocalImgService(tempRoot.toString(), DOMAIN);
    }

    @Test
    @DisplayName("이미지를 업로드하면 로컬 디렉터리에 파일이 저장되고 소문자 확장자가 유지된 URL을 반환한다.")
    void uploadsImageToLocalVolumeWithLowercaseExtension() throws IOException {
        // Arrange
        byte[] content = "fake-jpeg-bytes".getBytes(StandardCharsets.UTF_8);
        MultipartFile image = new MockMultipartFile("images", "shop.JPG", "image/jpeg", content);

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(image), "vintage");

        // Assert
        assertThat(urls).hasSize(1);
        String url = urls.get(0);
        assertThat(url).startsWith(DOMAIN + "/images/vintage/").endsWith(".jpg");

        String relativeKey = url.substring((DOMAIN + "/").length());
        Path savedFile = tempRoot.resolve(relativeKey);
        assertThat(savedFile).exists();
        assertThat(Files.readAllBytes(savedFile)).isEqualTo(content);
    }

    @Test
    @DisplayName("확장자가 없는 파일명이어도 예외 없이 저장된다.")
    void uploadsWithoutExtensionWhenFilenameHasNoDot() {
        // Arrange
        MultipartFile image = new MockMultipartFile("images", "shop", "image/jpeg", "dummy".getBytes());

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(image), "board");

        // Assert
        assertThat(urls).hasSize(1);
        String relativeKey = urls.get(0).substring((DOMAIN + "/").length());
        assertThat(relativeKey).startsWith("images/board/").doesNotContain(".");
        assertThat(tempRoot.resolve(relativeKey)).exists();
    }

    @Test
    @DisplayName("확장자 형태가 아닌 위험한 파일명은 확장자로 채택되지 않는다.")
    void ignoresSuspiciousExtension() {
        // Arrange
        MultipartFile image = new MockMultipartFile(
                "images", "shop.jpg/../../etc/passwd", "image/jpeg", "dummy".getBytes());

        // Act
        List<String> urls = localImgService.uploadImgList(List.of(image), "vintage");

        // Assert
        String relativeKey = urls.get(0).substring((DOMAIN + "/").length());
        assertThat(relativeKey)
                .startsWith("images/vintage/")
                .doesNotContain("..")
                .doesNotContain("passwd");
        assertThat(tempRoot.resolve(relativeKey)).exists();
    }

    @Test
    @DisplayName("도메인 끝에 슬래시가 포함되어 있어도 반환 URL에 이중 슬래시가 생기지 않는다.")
    void stripsTrailingSlashFromDomain() {
        // Arrange
        LocalImgService serviceWithSlash = new LocalImgService(tempRoot.toString(), DOMAIN + "/");
        MultipartFile image = new MockMultipartFile("images", "photo.png", "image/png", "png".getBytes());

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
        MultipartFile image = new MockMultipartFile("images", "a.jpg", "image/jpeg", "data".getBytes());

        // Act & Assert
        assertThatThrownBy(() -> localImgService.uploadImgList(List.of(image), "../../etc"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("삭제 요청 시 실제 로컬 파일이 제거된다.")
    void deletesUploadedImagesFromLocalVolume() {
        // Arrange
        MultipartFile img1 = new MockMultipartFile("images", "a.jpg", "image/jpeg", "1".getBytes());
        MultipartFile img2 = new MockMultipartFile("images", "b.png", "image/png", "2".getBytes());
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
