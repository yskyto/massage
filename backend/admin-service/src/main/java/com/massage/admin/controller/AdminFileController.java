package com.massage.admin.controller;

import com.massage.admin.service.vo.FileUploadVO;
import com.massage.common.result.MassageResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 管理端文件上传（本地磁盘存储，无 OSS 临时方案）。
 * 文件写入 massage.upload-dir 目录（与 ops-service 静态映射共享同一目录），
 * 返回完整可访问 URL（走网关 /uploads/** → ops-service 静态资源）。
 * 仅需登录（AdminAuthInterceptor 统一拦截），上传属通用能力，不挂权限点。
 * 生产环境接入 OSS 时，仅需替换本类存储实现，接口契约不变。
 */
@Slf4j
@RestController
@RequestMapping("/admin/files")
@RequiredArgsConstructor
public class AdminFileController {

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

    /**
     * 上传图片：按 yyyy/MM 目录归档，UUID 重命名，返回可访问 URL。
     */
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
            // 防路径穿越：最终目标必须仍在上传根目录内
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
}
