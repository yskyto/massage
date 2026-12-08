package com.massage.ops.api.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * Banner 新增/编辑请求（管理端）
 */
@Data
public class BannerSaveReq implements Serializable {

    /** Banner 名称（运营位标识） */
    private String bannerName;

    /** 图片 URL */
    private String imageUrl;

    /** 点击跳转类型：1 内部页面 2 外部链接 */
    private Integer linkType = 1;

    /** 跳转地址（内部页面填路由，外部链接填 URL） */
    private String linkUrl;

    /** 展示顺序（小在前） */
    private Integer sort = 0;

    /** 1 上架 0 下架 */
    private Integer status = 1;
}
