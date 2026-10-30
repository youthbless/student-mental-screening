package com.sms.utils;

import org.springframework.util.StringUtils;

/**
 * LIKE 模糊查询关键字处理。
 *
 * <p>把用户输入拼进 {@code LIKE #{keyword}} 之前必须转义 {@code \}、{@code %}、{@code _}，
 * 否则用户输入 {@code %} 会匹配全部记录、{@code _} 会变成任意单字符，搜索语义就被改写了。
 *
 * <p>本项目 SQL 统一写作 {@code LIKE #{keyword}}，未显式声明 {@code ESCAPE}，
 * 依赖 MySQL 默认的 {@code \} 转义符，因此转义序列固定为反斜杠形式。
 */
public final class SqlLike {

    private SqlLike() {
    }

    /**
     * 转义 LIKE 通配符，返回<strong>不含</strong> {@code %} 包裹的值。
     *
     * <p>适用于 MyBatis-Plus 的 {@code like(column, value)}（它自己会加 {@code %}），
     * 或调用方需要自行拼接模式的场景。
     *
     * @param value 已去除首尾空白的原始关键字，不能为 {@code null}
     * @return 转义后的字符串
     */
    public static String escape(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 生成 {@code %keyword%} 匹配模式，供 {@code LIKE #{keyword}} 直接使用。
     *
     * <p>内部会 {@code trim}；关键字为 {@code null} 或空白时返回 {@code null}，
     * Mapper 中的 {@code <if test="keyword != null">} 据此跳过该查询条件。
     *
     * @param keyword 用户输入，可为 {@code null}
     * @return 形如 {@code %abc%} 的模式串，或 {@code null}
     */
    public static String contains(String keyword) {
        return StringUtils.hasText(keyword) ? "%" + escape(keyword.trim()) + "%" : null;
    }
}
