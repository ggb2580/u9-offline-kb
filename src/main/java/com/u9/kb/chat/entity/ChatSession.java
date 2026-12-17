package com.u9.kb.chat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kb_chat_session")
public class ChatSession {

    @TableId(type = IdType.INPUT)
    private String id;

    private String visitorId;

    private String title;

    private Long createdAt;

    private Long updatedAt;

    private LocalDateTime recordTime;

    private LocalDateTime updateTime;

    private Integer deleted;
}
