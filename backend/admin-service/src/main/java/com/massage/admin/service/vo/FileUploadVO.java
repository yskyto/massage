package com.massage.admin.service.vo;

import lombok.Data;

/**
 * 文件上传结果 VO
 */
@Data
public class FileUploadVO {

    /** 可访问的图片完整 URL（upload-url-prefix + /uploads/yyyy/MM/文件名） */
    private String url;

    public FileUploadVO(String url) {
        this.url = url;
    }
}
