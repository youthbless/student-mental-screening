package com.sms.mapper.projection;

import com.sms.vo.RiskRecordVO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 只读查询元数据；服务转换为独立 VO 后才返回，不读取私密报告文本。 */
@Data
@EqualsAndHashCode(callSuper=true)
public class RiskEvidenceRow extends RiskRecordVO {
    private Boolean sourceValid;
    private String assessmentRuleVersion;
}
