package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 技师定位归档表（t_technician_location）
 * 归档表（INSERT-only + 逻辑删除），无 update_time。
 */
@Data
@TableName("t_technician_location")
public class TechnicianLocation implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 技师 ID */
    private Long technicianId;

    /** 经度 */
    private BigDecimal longitude;

    /** 纬度 */
    private BigDecimal latitude;

    /** 定位上报时间 */
    private LocalDateTime locationTime;

    @TableLogic
    @TableField("is_deleted")
    private Integer isDeleted;

    @TableField(fill = com.baomidou.mybatisplus.annotation.FieldFill.INSERT)
    private LocalDateTime createTime;
}
