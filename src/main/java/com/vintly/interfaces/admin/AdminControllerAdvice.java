package com.vintly.interfaces.admin;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/**
 * Thymeleaf 관리자 화면 전용 예외 처리기.
 *
 * <p>전역 {@code GlobalExceptionHandler(@RestControllerAdvice)}보다 높은 우선순위로 등록해
 * 관리자 화면에서 예외가 발생해도 JSON 대신 HTML 오류 페이지를 반환한다.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@ControllerAdvice(basePackages = "com.vintly.interfaces.admin")
public class AdminControllerAdvice {

    @ExceptionHandler(EntityNotFoundException.class)
    public String handleNotFound(EntityNotFoundException e, Model model, HttpServletResponse response) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        model.addAttribute("statusCode", 404);
        model.addAttribute("errorTitle", "대상을 찾을 수 없습니다.");
        model.addAttribute("errorMessage", e.getMessage());
        model.addAttribute("activeMenu", "");
        model.addAttribute("pageTitle", "오류 (404)");
        return "admin/error";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public String handleBadRequest(IllegalArgumentException e, Model model, HttpServletResponse response) {
        response.setStatus(HttpStatus.BAD_REQUEST.value());
        model.addAttribute("statusCode", 400);
        model.addAttribute("errorTitle", "잘못된 요청입니다.");
        model.addAttribute("errorMessage", e.getMessage());
        model.addAttribute("activeMenu", "");
        model.addAttribute("pageTitle", "오류 (400)");
        return "admin/error";
    }

    @ExceptionHandler(Exception.class)
    public String handleServerError(Exception e, Model model, HttpServletResponse response) {
        log.error("관리자 화면 처리 중 오류 발생", e);
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        model.addAttribute("statusCode", 500);
        model.addAttribute("errorTitle", "서버 오류가 발생했습니다.");
        model.addAttribute("errorMessage", "잠시 후 다시 시도해 주세요.");
        model.addAttribute("activeMenu", "");
        model.addAttribute("pageTitle", "오류 (500)");
        return "admin/error";
    }
}
