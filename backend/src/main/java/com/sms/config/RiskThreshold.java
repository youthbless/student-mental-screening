package com.sms.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.entity.ConfigItem;
import com.sms.mapper.ConfigItemMapper;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 风险分级阈值（可配置）。启动时从 config_item 表加载，未配置则使用内置默认值。
 */
@Data
@Component
public class RiskThreshold {

    /** PHQ-9 >= 该值判黄 */
    private int phq9Yellow = 10;
    /** PHQ-9 >= 该值判红 */
    private int phq9Red = 15;
    /** GAD-7 >= 该值判黄 */
    private int gad7Yellow = 10;
    /** GAD-7 >= 该值判红 */
    private int gad7Red = 15;
    /** PHQ-9 第 9 题（自伤意念）>= 该值直接判红（危机项） */
    private int crisisQ9 = 2;

    private final ConfigItemMapper configItemMapper;

    public RiskThreshold(ConfigItemMapper configItemMapper) {
        this.configItemMapper = configItemMapper;
    }

    /**
     * 从数据库加载阈值，覆盖默认值。找不到对应 key 时保持默认。
     */
    public void load() {
        List<ConfigItem> items = configItemMapper.selectList(new LambdaQueryWrapper<ConfigItem>()
                .in(ConfigItem::getConfigKey, "phq9.yellow", "phq9.red", "gad7.yellow", "gad7.red", "crisis.q9"));
        Map<String, String> map = items.stream()
                .collect(Collectors.toMap(ConfigItem::getConfigKey, ConfigItem::getConfigValue, (a, b) -> a));

        if (map.containsKey("phq9.yellow")) this.phq9Yellow = parseInt(map.get("phq9.yellow"), this.phq9Yellow);
        if (map.containsKey("phq9.red")) this.phq9Red = parseInt(map.get("phq9.red"), this.phq9Red);
        if (map.containsKey("gad7.yellow")) this.gad7Yellow = parseInt(map.get("gad7.yellow"), this.gad7Yellow);
        if (map.containsKey("gad7.red")) this.gad7Red = parseInt(map.get("gad7.red"), this.gad7Red);
        if (map.containsKey("crisis.q9")) this.crisisQ9 = parseInt(map.get("crisis.q9"), this.crisisQ9);
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return def;
        }
    }
}
