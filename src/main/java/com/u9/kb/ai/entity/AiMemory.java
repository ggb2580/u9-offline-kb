package com.u9.kb.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Agent 长期记忆条目。
 * 用于在跨会话场景下记住用户偏好、常用指令、重要事实等。
 */
@Data
@TableName("kb_ai_memory")
public class AiMemory {

    @TableId(type = IdType.INPUT)
    private String id;

    /** 记忆归属：admin:<role> 或 tenant:<id> */
    private String principal;

    /** 记忆类型：preference / fact / instruction / other */
    private String kind;

    /** 记忆标题（简短摘要） */
    private String title;

    /** 记忆正文 */
    private String content;

    /** 命中次数，便于做热度排序 */
    private Integer hitCount;

    /** 是否启用 */
    private Integer enabled;

    private LocalDateTime lastUsedAt;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
