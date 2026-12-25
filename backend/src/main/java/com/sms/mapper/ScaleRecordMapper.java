package com.sms.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.ScaleRecord;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ScaleRecordMapper extends BaseMapper<ScaleRecord> {
    default List<ScaleRecord> selectBatchRecords(Long userId, String batchId) {
        return selectList(new LambdaQueryWrapper<ScaleRecord>()
                .eq(ScaleRecord::getUserId, userId)
                .eq(ScaleRecord::getBatchId, batchId)
                .orderByAsc(ScaleRecord::getId));
    }
}
