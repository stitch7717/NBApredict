package com.nba.predict.service;

import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {

    /**
     * 保存一张图片到本地目录（UUID 重命名 + 后缀/MIME 双白名单，拒绝 SVG）。
     *
     * @param file   上传文件
     * @param subDir 子目录，如 forum
     * @return 可访问的相对 URL，形如 /api/uploads/forum/20261220/xxxx.jpg
     */
    String storeImage(MultipartFile file, String subDir);
}
