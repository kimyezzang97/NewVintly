package com.vintly.domain.img.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ImgTransactionHelperTest {

    @Mock
    private ImgService imgService;

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("트랜잭션 활성 상태에서 deleteAfterCommit은 커밋 전에는 호출하지 않고 커밋 후에만 삭제한다.")
    void deleteAfterCommit_runsOnlyAfterCommitWhenTransactionActive() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        List<String> paths = List.of("https://vintly.co.kr/images/board/1.jpg");

        // Act
        ImgTransactionHelper.deleteAfterCommit(imgService, paths);

        // Assert
        verify(imgService, never()).deleteImgList(anyList());

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(imgService).deleteImgList(paths);
    }

    @Test
    @DisplayName("트랜잭션이 비활성 상태일 때 deleteAfterCommit은 즉시 삭제한다.")
    void deleteAfterCommit_runsImmediatelyWithoutTransaction() {
        // Arrange
        List<String> paths = List.of("https://vintly.co.kr/images/board/1.jpg");

        // Act
        ImgTransactionHelper.deleteAfterCommit(imgService, paths);

        // Assert
        verify(imgService).deleteImgList(paths);
    }

    @Test
    @DisplayName("deleteOnRollback은 롤백 완료 시 삭제하고 커밋 시에는 삭제하지 않는다.")
    void deleteOnRollback_runsOnlyOnRollback() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        List<String> paths = List.of("https://vintly.co.kr/images/board/new.jpg");

        // Act — 커밋 케이스
        ImgTransactionHelper.deleteOnRollback(imgService, paths);
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        }
        verify(imgService, never()).deleteImgList(anyList());

        // Act — 롤백 케이스
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
        }

        // Assert
        verify(imgService).deleteImgList(paths);
    }

    @Test
    @DisplayName("커밋 후 스토리지 삭제에서 예외가 나도 예외를 전파하지 않고 안전하게 삼킨다.")
    void deleteAfterCommit_swallowsStorageException() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        List<String> paths = List.of("https://vintly.co.kr/images/board/1.jpg");
        willThrow(new RuntimeException("disk error")).given(imgService).deleteImgList(paths);

        // Act & Assert (no exception thrown)
        ImgTransactionHelper.deleteAfterCommit(imgService, paths);
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(imgService).deleteImgList(paths);
    }
}
