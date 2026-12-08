-- ============================================================
-- 技师域补表（阶段 B）幂等脚本
-- 库：massage_technician；重复执行安全
-- ============================================================
USE massage_technician;

-- 1. 技师资质材料表
CREATE TABLE IF NOT EXISTS t_technician_qualification (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '资质ID',
  technician_id BIGINT NOT NULL COMMENT '技师ID',
  qual_type TINYINT NOT NULL COMMENT '1身份证 2健康证 3技能证书',
  file_url VARCHAR(255) NOT NULL COMMENT '材料文件URL',
  status TINYINT NOT NULL DEFAULT '0' COMMENT '0待审 1通过 2驳回',
  remark VARCHAR(255) DEFAULT NULL COMMENT '审核备注/驳回原因',
  is_deleted TINYINT NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_tech (technician_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技师资质材料表';

-- 2. 服务分类表
CREATE TABLE IF NOT EXISTS t_service_category (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '分类ID',
  name VARCHAR(64) NOT NULL COMMENT '分类名：中式推拿/泰式SPA/精油SPA/理疗',
  icon VARCHAR(255) DEFAULT NULL,
  sort INT NOT NULL DEFAULT '0' COMMENT '展示排序',
  status TINYINT NOT NULL DEFAULT '1' COMMENT '1上架 0下架',
  is_deleted TINYINT NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务分类表';

-- 3. 服务项目表
CREATE TABLE IF NOT EXISTS t_service_item (
  id BIGINT NOT NULL AUTO_INCREMENT COMMENT '项目ID',
  category_id BIGINT NOT NULL COMMENT '分类ID',
  name VARCHAR(64) NOT NULL COMMENT '项目名',
  duration_min INT NOT NULL COMMENT '时长(分钟)',
  price DECIMAL(10,2) NOT NULL COMMENT '价格(元)',
  introduce VARCHAR(500) DEFAULT NULL COMMENT '项目介绍',
  status TINYINT NOT NULL DEFAULT '1' COMMENT '1上架 0下架',
  is_deleted TINYINT NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_cat (category_id),
  UNIQUE KEY uk_cat_name (category_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='服务项目表';

-- 4. 技师相册表
CREATE TABLE IF NOT EXISTS t_technician_album (
  id BIGINT NOT NULL AUTO_INCREMENT,
  technician_id BIGINT NOT NULL,
  img_url VARCHAR(255) NOT NULL,
  sort INT NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_tech (technician_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技师相册表';

-- 5. 技师可接时段表
CREATE TABLE IF NOT EXISTS t_technician_schedule (
  id BIGINT NOT NULL AUTO_INCREMENT,
  technician_id BIGINT NOT NULL,
  weekday TINYINT NOT NULL COMMENT '0-6 周日~周六',
  start_time VARCHAR(5) NOT NULL COMMENT 'HH:mm',
  end_time VARCHAR(5) NOT NULL COMMENT 'HH:mm',
  is_deleted TINYINT NOT NULL DEFAULT '0',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_tech (technician_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技师可接时段表';

-- 6. 技师信用分流水表（雏形）
CREATE TABLE IF NOT EXISTS t_technician_credit_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  technician_id BIGINT NOT NULL,
  change_score INT NOT NULL COMMENT '变动分，扣分为负',
  reason VARCHAR(255) NOT NULL COMMENT '原因：拒单/差评/投诉/爽约',
  biz_type VARCHAR(32) DEFAULT NULL COMMENT '业务类型：REJECT/COMPLAINT/NO_SHOW/INIT',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_tech (technician_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='技师信用分流水表';

-- 7. 主表状态语义扩展：4=驳回待修改（数据不变，仅注释）
ALTER TABLE t_technician
  MODIFY COLUMN status TINYINT NOT NULL DEFAULT '0' COMMENT '0待审核 1正常接单 2暂停接单 3封禁 4驳回待修改';

-- 8. 服务分类/项目种子数据（幂等：唯一键冲突即跳过）
INSERT IGNORE INTO t_service_category (id, name, sort, status) VALUES
  (1, '中式推拿', 1, 1),
  (2, '泰式SPA', 2, 1),
  (3, '精油SPA', 3, 1),
  (4, '理疗', 4, 1);

INSERT IGNORE INTO t_service_item (category_id, name, duration_min, price, introduce, status) VALUES
  (1, '中式全身推拿', 60, 168.00, '传统中式手法，疏通经络、缓解疲劳', 1),
  (1, '肩颈深度放松', 30, 98.00, '针对肩颈劳损，深度按压放松', 1),
  (2, '泰式古法拉伸', 90, 268.00, '泰式古法，全身拉伸与穴位按压', 1),
  (3, '精油全身SPA', 60, 198.00, '芳香精油全身护理，舒缓助眠', 1),
  (4, '中医理疗套餐', 60, 228.00, '艾灸+拔罐+推拿组合理疗', 1);
