package com.nba.predict.service.impl;

import com.nba.predict.common.ResultCode;
import com.nba.predict.exception.BusinessException;
import com.nba.predict.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 本地图片存储：后缀 + MIME 双白名单（禁止 SVG），UUID 重命名防路径遍历。
 */
@Slf4j
@Service
public class FileStorageServiceImpl implements FileStorageService {

    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** 扩展名 → 允许的 MIME 类型 */
    private static final Map<String, String> ALLOWED = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "gif", "image/gif",
            "webp", "image/webp"
    );

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Override
    public String storeImage(MultipartFile file, String subDir) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "上传文件不能为空");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "单张图片不能超过 5MB");
        }

        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        // 明确拒绝 SVG（可内嵌脚本，构成存储型 XSS）
        if ("svg".equals(ext) || "svgz".equals(ext) || "exe".equals(ext)) {
            throw new BusinessException(ResultCode.INVALID_FILE_TYPE);
        }
        String expectedMime = ALLOWED.get(ext);
        if (expectedMime == null) {
            throw new BusinessException(ResultCode.INVALID_FILE_TYPE);
        }

        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        boolean mimeOk = contentType.equals(expectedMime)
                || (expectedMime.equals("image/jpeg") && contentType.equals("image/jpg"));
        if (!mimeOk) {
            throw new BusinessException(ResultCode.INVALID_FILE_TYPE);
        }

        String safeSubDir = subDir == null ? "uploads" : subDir.replaceAll("[^a-zA-Z0-9_-]", "");
        String day = LocalDate.now().format(DAY_FMT);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path dir = base.resolve(safeSubDir).resolve(day).normalize();
            if (!dir.startsWith(base)) {
                throw new BusinessException(ResultCode.PARAM_ERROR, "非法存储路径");
            }
            Files.createDirectories(dir);
            Path target = dir.resolve(filename);
            file.transferTo(target.toFile());
            return "/api/uploads/" + safeSubDir + "/" + day + "/" + filename;
        } catch (IOException e) {
            log.error("保存上传图片失败: {}", e.getMessage(), e);
            throw new BusinessException(ResultCode.INTERNAL_ERROR, "文件保存失败");
        }
    }
}
