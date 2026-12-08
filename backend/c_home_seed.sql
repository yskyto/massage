-- ===== C 端首页数据真实化 =====

-- 1) 服务分类补满 8 个（金刚区 4x2 满格）
INSERT INTO massage_technician.t_service_category (name, sort, status) VALUES
('艾灸养生', 5, 1),
('足疗', 6, 1),
('非遗采耳', 7, 1),
('纤体塑形', 8, 1);

-- 2) 服务项目补齐（每个分类至少 1 个，热门服务横滑更丰富）
INSERT INTO massage_technician.t_service_item (category_id, name, duration_min, price, introduce, status) VALUES
(4, '通络理疗套餐', 60, 228.00, '经络疏通+拔罐，缓解酸痛', 1),
(5, '艾灸养生套餐', 45, 158.00, '温经散寒，调理亚健康', 1),
(5, '督脉艾灸', 60, 188.00, '督脉温灸，补阳祛湿', 1),
(6, '足底反射理疗', 60, 128.00, '足底反射区按压，放松解乏', 1),
(7, '古法采耳', 30, 98.00, '非遗古法采耳，耳道清洁舒缓', 1),
(8, '全身纤体塑形', 60, 268.00, '经络疏通+淋巴排毒塑形', 1);

-- 3) 技师数据真实化（昵称/技能标签/评分/信用分/介绍）
UPDATE massage_technician.t_technician SET nickname='静怡', real_name='王静怡', skill_tags='中式推拿,肩颈理疗', introduce='从业 8 年，擅长中式推拿与肩颈深度放松，手法沉稳细腻。', avg_score=4.9, credit_score=98 WHERE id=1;
UPDATE massage_technician.t_technician SET nickname='文轩', real_name='张文轩', skill_tags='中式推拿,足疗', introduce='从业 6 年，传统推拿与足疗经验丰富。', avg_score=4.7, credit_score=95 WHERE id=2;
UPDATE massage_technician.t_technician SET nickname='玉瑶', real_name='林玉瑶', skill_tags='精油SPA,泰式SPA', introduce='从业 7 年，精油芳香疗法与泰式拉伸见长。', avg_score=4.8, credit_score=96 WHERE id=3;
UPDATE massage_technician.t_technician SET nickname='思远', real_name='赵思远', skill_tags='泰式SPA,通络理疗', introduce='泰式古法拉伸与经络理疗双料技师。', avg_score=4.6, credit_score=93 WHERE id=4;
UPDATE massage_technician.t_technician SET nickname='志峰', real_name='王志峰', skill_tags='足疗,通络理疗', introduce='足底反射疗法 10 年，手法精准到位。', avg_score=4.7, credit_score=95 WHERE id=5;
UPDATE massage_technician.t_technician SET nickname='晓彤', real_name='李晓彤', skill_tags='精油SPA,艾灸养生', introduce='芳香精油护理与艾灸养生方向。', avg_score=4.8, credit_score=96, city_code='411300', status=1 WHERE id=6;
UPDATE massage_technician.t_technician SET nickname='小琳', real_name='张小琳', skill_tags='中式推拿,非遗采耳', introduce='中式推拿 + 非遗采耳双修，服务细致温柔。', avg_score=4.9, credit_score=97 WHERE id=7;
UPDATE massage_technician.t_technician SET nickname='阿杰', real_name='陈阿杰', skill_tags='中式推拿,艾灸养生', introduce='推拿艾灸综合型技师，体力充沛。', avg_score=4.6, credit_score=92 WHERE id=8;

-- 4) 启用第 3 条 Banner（夜间放松专场）
UPDATE massage_ops.t_banner SET status=1, sort=3 WHERE id=3;
