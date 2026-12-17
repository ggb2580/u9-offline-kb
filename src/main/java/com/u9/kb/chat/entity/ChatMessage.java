package com.u9.kb.chat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kb_chat_message")
public class ChatMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String sessionId;

    private String msgId;

    private String role;

    private String payloadJson;

    private Integer sortNo;

    private Long msgTime;

    private LocalDateTime createdAt;

    private Integer deleted;
}
