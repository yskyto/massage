package com.massage.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户画像实体（P1-2）：profile_json 为 LLM 抽取的稳定偏好 JSON（gender/city/preferred_items/
 * usual_technician/preferred_time/notes），仅存"对话中用户自述或明确偏好"的事实，禁止推断补全。
 */
@Data
@TableName("ai_user_profile")
public class ChatProfileEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户 ID（登录用户才有画像；游客不抽取） */
    private Long userId;

    /** 画像 JSON 文本 */
    private String profileJson;

    /** 乐观锁版本（并发抽取防覆盖） */
    private Integer version;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
