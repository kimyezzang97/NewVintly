package com.vintly.interfaces.presentation;

import com.vintly.interfaces.board.BoardCommentException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler("10MB", "100MB");
        mockMvc = MockMvcBuilders.standaloneSetup(new TestBoardCommentExceptionController())
                .setControllerAdvice(handler)
                .build();
    }

    @Test
    @DisplayName("BoardCommentException 5종이 각각 404/400/403 ApiResponse로 매핑된다.")
    void boardCommentExceptionsAreMapped() throws Exception {
        mockMvc.perform(get("/test/parent-not-found"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.msg").value("부모 댓글을 찾을 수 없습니다."));

        mockMvc.perform(get("/test/parent-mismatch"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("부모 댓글이 다른 게시글에 속합니다."));

        mockMvc.perform(get("/test/reply-depth"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("대댓글에는 댓글을 달 수 없습니다."));

        mockMvc.perform(get("/test/not-found"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(404))
                .andExpect(jsonPath("$.msg").value("댓글을 찾을 수 없습니다."));

        mockMvc.perform(get("/test/not-owned"))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.msg").value("본인의 댓글이 아닙니다."));
    }

    @Test
    @DisplayName("fieldErrors가 비어 있고 글로벌 ObjectError만 있어도 IndexOutOfBoundsException 없이 메시지를 반환한다.")
    void processValidationError_handlesGlobalObjectErrorWithoutFieldErrors() throws Exception {
        // Arrange
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
        bindingResult.addError(new ObjectError("target", "객체 수준 검증 실패"));
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyTarget", String.class);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(new MethodParameter(method, 0), bindingResult);

        // Act
        ApiResponse<?> response = handler.processValidationError(ex);

        // Assert
        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo(400);
        assertThat(response.msg()).isEqualTo("객체 수준 검증 실패");
    }

    @Test
    @DisplayName("ConstraintViolationException 발생 시 실제 위반 메시지를 반환한다.")
    void pathValidationError_returnsActualViolationMessage() {
        // Arrange
        @SuppressWarnings("unchecked")
        ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
        when(violation.getMessage()).thenReturn("이메일 형식이 올바르지 않습니다.");
        ConstraintViolationException ex = new ConstraintViolationException(Set.of(violation));

        // Act
        ApiResponse<?> response = handler.pathValidationError(ex);

        // Assert
        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo(400);
        assertThat(response.msg()).isEqualTo("이메일 형식이 올바르지 않습니다.");
    }

    @SuppressWarnings("unused")
    private void dummyTarget(String value) {
    }

    @RestController
    static class TestBoardCommentExceptionController {
        @GetMapping("/test/parent-not-found")
        public void parentNotFound() {
            throw new BoardCommentException.ParentCommentNotFoundException();
        }

        @GetMapping("/test/parent-mismatch")
        public void parentMismatch() {
            throw new BoardCommentException.ParentCommentMismatchException();
        }

        @GetMapping("/test/reply-depth")
        public void replyDepth() {
            throw new BoardCommentException.ReplyDepthExceededException();
        }

        @GetMapping("/test/not-found")
        public void notFound() {
            throw new BoardCommentException.CommentNotFoundException();
        }

        @GetMapping("/test/not-owned")
        public void notOwned() {
            throw new BoardCommentException.CommentNotOwnedException();
        }
    }
}
