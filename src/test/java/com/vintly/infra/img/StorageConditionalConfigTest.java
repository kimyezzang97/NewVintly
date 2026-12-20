package com.vintly.infra.img;

import com.vintly.domain.img.service.ImgService;
import com.vintly.infra.config.aws.AwsConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.services.s3.S3Client;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * storage.type 프로퍼티에 따른 ImgService / AwsConfig 조건부 빈 등록 검증.
 *
 * NAS(local) 환경에서는 AWS 자격증명이 전혀 없어도 컨텍스트가 정상 기동되어야 한다.
 */
class StorageConditionalConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(LocalImgService.class, S3ImgService.class, AwsConfig.class);

    @Test
    @DisplayName("storage.type=local이면 AWS 설정 없이 LocalImgService만 등록된다.")
    void loadsOnlyLocalImgServiceWhenStorageTypeIsLocal(@TempDir Path tempDir) {
        // Arrange & Act & Assert
        contextRunner
                .withPropertyValues(
                        "storage.type=local",
                        "storage.local.root-dir=" + tempDir,
                        "storage.local.domain=https://vintly.co.kr"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ImgService.class);
                    assertThat(context).hasSingleBean(LocalImgService.class);
                    assertThat(context).doesNotHaveBean(S3ImgService.class);
                    assertThat(context).doesNotHaveBean(S3Client.class);
                });
    }

    @Test
    @DisplayName("storage.type 미지정(기본값) 또는 s3이면 S3ImgService와 S3Client가 등록된다.")
    void loadsS3ImgServiceByDefault() {
        // Arrange & Act & Assert
        contextRunner
                .withPropertyValues(
                        "cloud.aws.credentials.access-key=test-ak",
                        "cloud.aws.credentials.secret-key=test-sk",
                        "cloud.aws.region.static=ap-northeast-2",
                        "cloud.aws.s3.bucket=test-bucket",
                        "cloud.aws.s3.domain=https://test.s3.amazonaws.com"
                )
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ImgService.class);
                    assertThat(context).hasSingleBean(S3ImgService.class);
                    assertThat(context).hasSingleBean(S3Client.class);
                    assertThat(context).doesNotHaveBean(LocalImgService.class);
                });
    }
}
