package com.sms.common;

import java.util.*;

/** 管理员日志目录独立于教师筛查审计；新增动作须明确加入此范围。 */
public final class AdminAuditActions {
    private static final Map<String,String> TYPES;
    static {
        var values=new LinkedHashMap<String,String>();
        add(values,"AUTH","用户登录","学生注册","用户登出");
        add(values,"ACCOUNT","创建账号","启用账号","停用账号","分配角色","重置密码");
        add(values,"CLASS","创建班级","更新班级","删除空班级","分配学生班级","学生移班","移出班级");
        add(values,"KNOWLEDGE","新增知识内容","修订知识内容","登记知识专业审核","启用知识内容","停用知识内容");
        add(values,"RESOURCE","新增求助资源","修订求助资源","启用求助资源","停用求助资源");
        TYPES=Collections.unmodifiableMap(values);
    }
    private static void add(Map<String,String> values,String type,String...actions){for(String action:actions)values.put(action,type);}
    public static List<String> values(){return List.copyOf(TYPES.keySet());}
    public static String type(String action){return TYPES.get(action);}
    private AdminAuditActions(){}
}
