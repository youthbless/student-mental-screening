package com.sms.vo;

import lombok.Data;
import java.time.LocalDate;

/** 学生目录只读投影，不公开内部核对依据和管理员身份。 */
@Data
public class HelpResourceVO {
    private Long id;
    private String resourceName;
    private String contact;
    private String description;
    private LocalDate verifiedOn;
}
