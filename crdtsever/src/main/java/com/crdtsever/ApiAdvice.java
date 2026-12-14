package com.crdtsever;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

@RestControllerAdvice(basePackages = "com.crdtsever")
public class ApiAdvice implements ResponseBodyAdvice<Object> {
    private static final Logger log = LoggerFactory.getLogger(ApiAdvice.class);

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    static class Result {
        private int code;
        private String message;
        @ToString.Exclude private Object data;
    }

    @Override
    public boolean supports(
            MethodParameter method, Class<? extends HttpMessageConverter<?>> converter) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter method,
            MediaType type,
            Class<? extends HttpMessageConverter<?>> converter,
            ServerHttpRequest request,
            ServerHttpResponse response) {
        return body instanceof Result ? body : new Result(0, "", body);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Result> error(Exception ex) {
        if (ex instanceof ResponseStatusException status) {
            return failure(status.getStatusCode(), status.getReason());
        }
        if (ex instanceof HttpMessageNotReadableException || ex instanceof TypeMismatchException) {
            return failure(HttpStatus.BAD_REQUEST, "请求参数不合法");
        }
        if (ex instanceof ErrorResponse error) {
            return failure(error.getStatusCode(), "请求错误");
        }
        log.error("服务内部错误", ex);
        return failure(HttpStatus.INTERNAL_SERVER_ERROR, "服务内部错误");
    }

    private ResponseEntity<Result> failure(HttpStatusCode status, String message) {
        return ResponseEntity.status(status)
                .body(new Result(status.value() * 100 + 1, message, null));
    }
}
