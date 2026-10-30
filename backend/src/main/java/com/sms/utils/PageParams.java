package com.sms.utils;

import com.sms.common.BizException;

/**
 * 列表接口的分页参数校验。
 *
 * <p>页码从 1 开始、每页最多 50 条是全项目统一的分页口径。此前这段判断以
 * {@code validatePage} / {@code pageSize} 等不同名字复制在多个 Service 里，
 * 改口径时容易漏改，故收敛到这里。
 *
 * <p>提示文案与历史接口逐字保持一致，前端会直接展示该 {@code message}。
 *
 * <p>两个接口保留各自的校验，未走本类：
 * {@code AdminUserService.list} 把分页与关键字长度合并成一条提示，
 * {@code AssessmentService.list} 使用另一套文案；两者都是用户可见消息，
 * 改动即行为变更，故维持原样。
 */
public final class PageParams {

    /** 页码下限。 */
    public static final int MIN_PAGE = 1;

    /** 每页条数下限。 */
    public static final int MIN_SIZE = 1;

    /** 每页条数上限，避免一次拉取过多数据拖慢响应。 */
    public static final int MAX_SIZE = 50;

    private PageParams() {
    }

    /**
     * 校验分页参数，不合法时抛出 400。
     *
     * @param page 页码，从 1 开始
     * @param size 每页条数，1–50
     * @throws BizException 参数越界时抛出，错误码 400
     */
    public static void validate(int page, int size) {
        if (page < MIN_PAGE || size < MIN_SIZE || size > MAX_SIZE) {
            throw new BizException(400, "页码须大于 0，每页 1–50 条");
        }
    }
}
