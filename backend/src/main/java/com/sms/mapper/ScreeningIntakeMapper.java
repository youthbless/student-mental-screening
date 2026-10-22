package com.sms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sms.entity.ScreeningIntake;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ScreeningIntakeMapper extends BaseMapper<ScreeningIntake> {
    @Update("UPDATE screening_intake SET share_summary=0 WHERE user_id=#{userId} AND share_summary=1")
    int revokeSharing(@Param("userId") Long userId);
}
