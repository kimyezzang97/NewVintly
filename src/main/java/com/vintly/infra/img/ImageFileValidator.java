package com.vintly.infra.img;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.Set;

/**
 * 업로드 이미지 파일의 확장자 화이트리스트 + 실제 파일 헤더(매직바이트) 검증기.
 *
 * <p>NAS 로컬 볼륨 + Nginx 정적 서빙 구조에서는 이미지가 서비스와 동일 출처({@code https://vintly.co.kr/images/...})에서
 * 제공되므로, {@code .html}/{@code .svg}/{@code .js} 업로드나 확장자 위장 파일을 반드시 업로드 시점에 차단해야 한다.
 */
public final class ImageFileValidator {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(".jpg", ".jpeg", ".png", ".webp", ".gif");
    private static final int HEADER_PROBE_SIZE = 12;

    private ImageFileValidator() {
    }

    public record ValidatedImage(String extension, String contentType) {
    }

    public static ValidatedImage validate(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("비어 있는 이미지 파일은 업로드할 수 없습니다.");
        }

        Optional<String> requestedExt = extractAndValidateExtension(image.getOriginalFilename());
        DetectedFormat detected = detectMagicBytes(image);

        if (requestedExt.isPresent() && !detected.matchesExtension(requestedExt.get())) {
            throw new IllegalArgumentException("파일 확장자와 실제 이미지 형식이 일치하지 않습니다.");
        }

        String finalExtension = requestedExt.orElse(detected.defaultExtension);
        return new ValidatedImage(finalExtension, detected.contentType);
    }

    private static Optional<String> extractAndValidateExtension(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return Optional.empty();
        }
        // 경로 구분자나 상위 경로 탐색 문자가 포함된 파일명은 즉시 거부
        if (originalFilename.contains("..") || originalFilename.contains("/") || originalFilename.contains("\\")) {
            throw new IllegalArgumentException("허용되지 않은 파일명입니다.");
        }

        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex < 0) {
            return Optional.empty();
        }
        if (dotIndex == originalFilename.length() - 1) {
            throw new IllegalArgumentException("지원하지 않는 이미지 형식입니다. (jpg, jpeg, png, webp, gif만 허용)");
        }

        String ext = originalFilename.substring(dotIndex).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new IllegalArgumentException("지원하지 않는 이미지 형식입니다. (jpg, jpeg, png, webp, gif만 허용)");
        }
        return Optional.of(ext);
    }

    private static DetectedFormat detectMagicBytes(MultipartFile image) {
        byte[] header = new byte[HEADER_PROBE_SIZE];
        int bytesRead;
        try (InputStream is = image.getInputStream()) {
            bytesRead = is.readNBytes(header, 0, HEADER_PROBE_SIZE);
        } catch (IOException e) {
            throw new IllegalArgumentException("이미지 파일을 읽을 수 없습니다.", e);
        }

        if (isJpeg(header, bytesRead)) {
            return DetectedFormat.JPEG;
        }
        if (isPng(header, bytesRead)) {
            return DetectedFormat.PNG;
        }
        if (isGif(header, bytesRead)) {
            return DetectedFormat.GIF;
        }
        if (isWebp(header, bytesRead)) {
            return DetectedFormat.WEBP;
        }
        throw new IllegalArgumentException("유효한 이미지 파일이 아닙니다. (jpg, jpeg, png, webp, gif만 허용)");
    }

    private static boolean isJpeg(byte[] b, int len) {
        return len >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] b, int len) {
        return len >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && (b[4] & 0xFF) == 0x0D && (b[5] & 0xFF) == 0x0A
                && (b[6] & 0xFF) == 0x1A && (b[7] & 0xFF) == 0x0A;
    }

    private static boolean isGif(byte[] b, int len) {
        return len >= 6
                && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                && (b[4] == '7' || b[4] == '9') && b[5] == 'a';
    }

    private static boolean isWebp(byte[] b, int len) {
        return len >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
    }

    private enum DetectedFormat {
        JPEG(".jpg", "image/jpeg", Set.of(".jpg", ".jpeg")),
        PNG(".png", "image/png", Set.of(".png")),
        GIF(".gif", "image/gif", Set.of(".gif")),
        WEBP(".webp", "image/webp", Set.of(".webp"));

        private final String defaultExtension;
        private final String contentType;
        private final Set<String> matchingExtensions;

        DetectedFormat(String defaultExtension, String contentType, Set<String> matchingExtensions) {
            this.defaultExtension = defaultExtension;
            this.contentType = contentType;
            this.matchingExtensions = matchingExtensions;
        }

        boolean matchesExtension(String ext) {
            return matchingExtensions.contains(ext);
        }
    }
}
