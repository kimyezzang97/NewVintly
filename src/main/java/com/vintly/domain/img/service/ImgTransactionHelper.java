package com.vintly.domain.img.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

/**
 * DB 트랜잭션 경계와 외부 파일 스토리지(NAS/S3) 삭제 작업을 동기화하는 헬퍼.
 *
 * <ul>
 *   <li>{@link #deleteAfterCommit}: 기존 이미지 삭제를 DB 커밋 이후로 미뤄 롤백 시 파일 유실을 방지한다.</li>
 *   <li>{@link #deleteOnRollback}: 새로 업로드한 이미지를 DB 롤백 시 보상 삭제해 고아 파일 누수를 방지한다.</li>
 * </ul>
 */
@Slf4j
public final class ImgTransactionHelper {

    private ImgTransactionHelper() {
    }

    public static void deleteAfterCommit(ImgService imgService, List<String> paths) {
        if (imgService == null || paths == null || paths.isEmpty()) {
            return;
        }
        List<String> snapshot = List.copyOf(paths);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safeDelete(imgService, snapshot, "커밋 후");
                }
            });
            return;
        }
        safeDelete(imgService, snapshot, "즉시");
    }

    public static void deleteOnRollback(ImgService imgService, List<String> paths) {
        if (imgService == null || paths == null || paths.isEmpty()) {
            return;
        }
        List<String> snapshot = List.copyOf(paths);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        safeDelete(imgService, snapshot, "롤백 보상");
                    }
                }
            });
        }
    }

    private static void safeDelete(ImgService imgService, List<String> paths, String phase) {
        try {
            imgService.deleteImgList(paths);
        } catch (RuntimeException e) {
            log.error("이미지 {} 삭제 중 오류 발생 - paths: {}", phase, paths, e);
        }
    }
}
