package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 技师信用分流水表（t_technician_credit_log）
 * 流水为 INSERT-only 归档，无逻辑删除与更新时间。
 */
@Data
@TableName("t_technician_credit_log")
public class TechnicianCreditLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 技师 ID */
    private Long technicianId;

    /** 变动分（扣分为负） */
    private Integer changeScore;

    /** 原因：拒单/差评/投诉/爽约 */
    private String reason;

    /** 业务类型：REJECT/COMPLAINT/NO_SHOW/INIT */
    private String bizType;

    /** 创建时间（默认当前时间，不依赖自动填充） */
    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createTime;
}
