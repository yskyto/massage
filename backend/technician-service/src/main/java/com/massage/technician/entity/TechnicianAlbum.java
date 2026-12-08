package com.massage.technician.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 技师相册表（t_technician_album）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_technician_album")
public class TechnicianAlbum extends BaseEntity {

    /** 技师 ID */
    private Long technicianId;

    /** 图片 URL */
    private String imgUrl;

    /** 展示排序 */
    private Integer sort;
}
