package com.massage.client.controller;

import com.massage.common.result.MassageResult;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * C 端文件上传（本地磁盘存储，无 OSS 临时方案；与 admin-service 共享同一 upload-dir，
 * 经网关 /uploads/** → ops-service 静态资源对外访问）。
 * C 端评价图片、头像等走本接口；登录即用，不挂权限点。
 */
@Slf4j
@RestController
@RequestMapping("/client/files")
@RequiredArgsConstructor
public class ClientFileController {

    /** 单文件大小上限：5MB */
    private static final long MAX_SIZE = 5L * 1024 * 1024;

    /** 图片扩展名白名单（防上传可执行文件） */
    private static final Set<String> ALLOWED_EXTS = Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp");

    /** 文件物理存储根目录（来自公共配置 common.yml） */
    @Value("${massage.upload-dir}")
    private String uploadDir;

    /** 对外访问前缀（走网关统一入口，换环境改配置即可） */
    @Value("${massage.upload-url-prefix:http://localhost:8000}")
    private String uploadUrlPrefix;

    /** 上传图片：按 yyyy/MM 目录归档，UUID 重命名，返回可访问 URL */
    @PostMapping("/upload")
    public MassageResult<FileUploadVO> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return MassageResult.error("上传文件不能为空");
        }
        if (file.getSize() > MAX_SIZE) {
            return MassageResult.error("文件大小不能超过 5MB");
        }
        String ext = resolveExt(file.getOriginalFilename());
        if (!ALLOWED_EXTS.contains(ext)) {
            return MassageResult.error("仅支持 jpg / png / gif / webp / bmp 图片格式");
        }

        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path dir = root.resolve(datePath).normalize();
            Files.createDirectories(dir);
            Path target = dir.resolve(filename).normalize();
            if (!target.startsWith(root)) {
                return MassageResult.error("非法文件路径");
            }
            file.transferTo(target.toFile());
            String url = uploadUrlPrefix + "/uploads/" + datePath + "/" + filename;
            return MassageResult.success(new FileUploadVO(url));
        } catch (IOException e) {
            log.error("文件保存失败: {}", e.getMessage());
            return MassageResult.error("文件保存失败，请稍后重试");
        }
    }

    private String resolveExt(String originalFilename) {
        if (originalFilename == null || !originalFilename.contains(".")) {
            return "";
        }
        return originalFilename.substring(originalFilename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    @Data
    public static class FileUploadVO implements Serializable {
        /** 可访问的图片完整 URL（upload-url-prefix + /uploads/yyyy/MM/文件名） */
        private String url;

        public FileUploadVO(String url) {
            this.url = url;
        }
    }
}
