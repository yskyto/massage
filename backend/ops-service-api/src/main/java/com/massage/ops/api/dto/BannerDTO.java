package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 首页 Banner 运营位信息（对外暴露）
 */
@Data
public class BannerDTO implements Serializable {

    private Long id;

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

    private LocalDateTime createTime;
}
