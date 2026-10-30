package com.sms.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.converter.HttpMessageNotReadableException;

/**
 * 全局异常处理。
 *
 * <p>响应体统一为 {@code Result{code,message,data}}；HTTP 状态码另按语义返回：
 * 401 未认证、403 无权限、404 资源不存在、400 参数错误、500 内部错误，
 * 与 ADR-011 的"外班资源按 404 口径"等 HTTP 语义一致。
 *
 * <p>业务码（1001 起，如"请先签署知情同意书""用户名或密码错误"）与成功码 200
 * 仍返回 HTTP 200：请求在传输层被正常处理，业务结论以 body.code 为准。
 * 前端 {@code utils/request.js} 在错误分支同时识别两者。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Result<Void>> handleBiz(BizException e) {
        return ResponseEntity.status(httpStatus(e.getCode()))
                .body(Result.fail(e.getCode(), e.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<Result<Void>> handleValid(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = fieldError == null ? "参数校验失败" : fieldError.getDefaultMessage();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.fail(ResultCode.BAD_REQUEST.getCode(), msg));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Result<Void>> handleUnreadableBody(HttpMessageNotReadableException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Result.fail(ResultCode.BAD_REQUEST.getCode(), "请求内容缺失或格式不正确"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleException(Exception e) {
        log.error("系统异常", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.fail(ResultCode.ERROR.getCode(), "系统内部错误，请稍后重试"));
    }

    /**
     * code 落在 400-599 时映射为对应 HTTP 状态；业务码与 200 保持 HTTP 200。
     * 不认识的 4xx/599（当前不存在）经 resolve 返回 null，回落 200 保证响应不因状态映射失败而崩溃。
     */
    private HttpStatus httpStatus(int code) {
        if (code >= 400 && code < 600) {
            HttpStatus resolved = HttpStatus.resolve(code);
            if (resolved != null) {
                return resolved;
            }
        }
        return HttpStatus.OK;
    }
}
