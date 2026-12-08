-- ============================================================
-- 客服 Agent 会话记忆持久化（权威存储）
-- 分层：Redis = 热缓存（TTL 604800s）；本库 = 温层权威存储（异步落库）
-- 使用：先执行本脚本建库建表，再开启 massage.ai.chat.persistence.enabled=true
-- ============================================================

CREATE DATABASE IF NOT EXISTS massage_ai
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE massage_ai;

-- 会话表（一会话一行；message_count 为当前已落库消息数）
CREATE TABLE IF NOT EXISTS ai_chat_session (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  conversation_id VARCHAR(64) NOT NULL COMMENT '会话ID（业务主键，全局唯一）',
  user_id        BIGINT       NULL COMMENT '用户ID（游客匿名会话为 NULL）',
  status         TINYINT      NOT NULL DEFAULT 0 COMMENT '状态：0=活跃 1=已归档',
  message_count  INT          NOT NULL DEFAULT 0 COMMENT '已落库消息数（seq_no 从 1 递增的依据）',
  is_deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=已删',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_conversation (conversation_id),
  KEY idx_user (user_id)
) ENGINE=InnoDB COMMENT='客服会话';

-- 已建库升级（游客会话 user_id 可空；幂等，重复执行无副作用）
ALTER TABLE ai_chat_session MODIFY COLUMN user_id BIGINT NULL COMMENT '用户ID（游客匿名会话为 NULL）';

-- 消息表（幂等键：conversation_id + seq_no，异步落库并发/重试不产生重复）
CREATE TABLE IF NOT EXISTS ai_chat_message (
  id              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  conversation_id VARCHAR(64)  NOT NULL COMMENT '会话ID',
  seq_no          INT          NOT NULL COMMENT '会话内消息序号（从 1 递增，幂等键）',
  role            VARCHAR(16)  NOT NULL COMMENT '角色：user / assistant / system',
  content         MEDIUMTEXT   NOT NULL COMMENT '消息内容',
  token_count     INT          NOT NULL DEFAULT 0 COMMENT '消息 token 估算',
  is_deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=已删',
  created_at      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_conv_seq (conversation_id, seq_no),
  KEY idx_conv_created (conversation_id, created_at)
) ENGINE=InnoDB COMMENT='客服消息';

-- ============================================================
-- 用户画像表（P1-2 长期画像：跨会话记住稳定偏好，老用户不被当新客）
-- 写入：ChatProfileExtractor 异步抽取（qwen-flash 低成本，按用户节流）
-- 读取：ChatService 会话上下文最前注入（仅登录用户，预算受 profile 注入限制）
-- 幂等：user_id 唯一；version 乐观锁防并发抽取覆盖
-- ============================================================
CREATE TABLE IF NOT EXISTS ai_user_profile (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id      BIGINT       NOT NULL COMMENT '用户ID',
  profile_json JSON         NOT NULL COMMENT '画像 JSON：gender/city/preferred_items/usual_technician/preferred_time/notes',
  version      INT          NOT NULL DEFAULT 0 COMMENT '版本（乐观锁，并发抽取防覆盖）',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user (user_id)
) ENGINE=InnoDB COMMENT='客服用户画像';
