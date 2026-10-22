package com.sms.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.mapper.TeacherTaskResultMapper;
import com.sms.vo.TeacherTaskResultVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class TeacherTaskResultService {
    private final TeacherTaskResultMapper mapper;
    private final TeacherDataScope scope;
    public TeacherTaskResultService(TeacherTaskResultMapper mapper, TeacherDataScope scope) {
        this.mapper=mapper; this.scope=scope;
    }

    @Transactional(readOnly=true)
    public Page<TeacherTaskResultVO> results(Long taskId, int page, int size, String keyword) {
        Long teacherId=scope.teacherId();
        if (taskId==null || taskId<1) throw new BizException(400,"任务 ID 不正确");
        if (page<1 || size<1 || size>50) throw new BizException(400,"页码须大于 0，每页 1–50 条");
        if (keyword!=null && keyword.length()>80) throw new BizException(400,"搜索词最多 80 个字符");
        String term=StringUtils.hasText(keyword) ? "%"+keyword.trim().replace("\\","\\\\")
                .replace("%","\\%").replace("_","\\_")+"%" : null;
        if (mapper.ownedTask(taskId,teacherId)==null) throw new BizException(ResultCode.NOT_FOUND);
        // 保留完整查询的 count，不能让分页优化删去授权及本轮来源关联。
        Page<TeacherTaskResultVO> pagination=new Page<>(page,size);
        pagination.setOptimizeCountSql(false);
        return mapper.results(pagination,taskId,teacherId,term,ConsentService.VERSION);
    }
}
