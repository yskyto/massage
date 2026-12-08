package com.massage.ops.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.massage.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 首页 Banner 运营位（massage_ops.t_banner）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_banner")
public class Banner extends BaseEntity {

    /** Banner 名称（运营位标识） */
    private String bannerName;

    /** 图片 URL */
    private String imageUrl;

    /** 点击跳转类型：1 内部页面 2 外部链接 */
    private Integer linkType;

    /** 跳转地址（内部页面填路由，外部链接填 URL） */
    private String linkUrl;

    /** 展示顺序（小在前） */
    private Integer sort;

    /** 1 上架 0 下架 */
    private Integer status;
}
