package com.eventcraft.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.validation.BindException;
import org.springframework.web.server.ResponseStatusException;
import com.eventcraft.service.GenerationRateLimitException;

@ControllerAdvice
public class NotFoundExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(NotFoundExceptionHandler.class);

    @ExceptionHandler(ResponseStatusException.class)
    public String handleResponseStatus(ResponseStatusException exception, Model model,
                                       jakarta.servlet.http.HttpServletResponse response) {
        if (exception.getStatusCode() == HttpStatus.NOT_FOUND) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            return "error/404";
        }
        int status = exception.getStatusCode().value();
        response.setStatus(status);
        if (status == HttpStatus.BAD_REQUEST.value()) return "error/400";
        if (status == HttpStatus.FORBIDDEN.value()) return "error/403";
        if (status == HttpStatus.TOO_MANY_REQUESTS.value()) return "error/429";
        model.addAttribute("status", exception.getStatusCode().value());
        return "error/500";
    }

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDenied(jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(HttpStatus.FORBIDDEN.value());
        return "error/403";
    }

    @ExceptionHandler(GenerationRateLimitException.class)
    public String handleGenerationLimit(jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        return "error/429";
    }

    @ExceptionHandler({BindException.class, MethodArgumentNotValidException.class})
    public String handleValidation(jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(HttpStatus.BAD_REQUEST.value());
        return "error/400";
    }

    @ExceptionHandler(Exception.class)
    public String handleUnexpected(Exception exception, jakarta.servlet.http.HttpServletResponse response) {
        log.error("Permintaan gagal diproses ({})", exception.getClass().getSimpleName());
        response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
        return "error/500";
    }
}
