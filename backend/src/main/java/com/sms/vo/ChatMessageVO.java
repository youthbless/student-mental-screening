package com.sms.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.sms.entity.ChatMessage;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 共情对话消息的对外视图。
 *
 * <p>不携带 userId：聊天历史只返回学生本人的消息（Controller 已按当前登录人过滤），
 * 再暴露行内的 userId 对前端无意义，且 DB 中 user_id 与账号体系关联，没必要下发。
 */
@Data
public class ChatMessageVO {

    private Long id;

    /** USER / ASSISTANT */
    private String role;

    private String content;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    public static ChatMessageVO from(ChatMessage message) {
        ChatMessageVO vo = new ChatMessageVO();
        vo.setId(message.getId());
        vo.setRole(message.getRole());
        vo.setContent(message.getContent());
        vo.setCreatedAt(message.getCreatedAt());
        return vo;
    }
}
