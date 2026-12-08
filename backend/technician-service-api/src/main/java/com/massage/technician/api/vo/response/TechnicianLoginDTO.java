package com.massage.technician.api.vo.response;

import lombok.Data;

/**
 * 技师登录结果：JWT（技师域签发，sub=technicianId）+ 技师信息。
 * 前端工作台以该 token 调用 /client-service/client/technician/** 接口。
 */
@Data
public class TechnicianLoginDTO {

    /** 技师域 JWT（Bearer 前缀由前端拼接） */
    private String token;

    /** 技师完整信息（含审核状态/资质/相册/可接时段） */
    private TechnicianDTO technician;
}
