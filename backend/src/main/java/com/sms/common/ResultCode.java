package com.sms.common;

/**
 * 业务状态码
 */
public enum ResultCode {

    SUCCESS(200, "ok"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    ERROR(500, "系统内部错误"),
    CONSENT_REQUIRED(1001, "请先签署知情同意书"),
    CONSENT_ALREADY(1002, "已签署过知情同意书"),
    LOGIN_FAILED(1003, "用户名或密码错误"),
    LLM_ERROR(1004, "AI 服务暂不可用，已使用兜底内容"),
    RATE_LIMITED(1005, "请求过于频繁，请稍后再试"),
    USERNAME_EXISTS(1006, "用户名已被注册"),
    STUDENT_NO_EXISTS(1007, "该学号已注册"),
    CHAT_CLEARED(1008, "聊天记录已清空，请重新发送");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
