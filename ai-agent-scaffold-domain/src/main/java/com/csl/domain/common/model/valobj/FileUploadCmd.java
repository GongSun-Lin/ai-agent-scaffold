package com.csl.domain.common.model.valobj;

import cn.hutool.core.io.FileUtil;
import com.csl.types.enums.common.ResponseCode;
import com.csl.types.enums.file.FileUploadBizEnum;
import com.csl.types.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

import java.io.InputStream;
import java.util.Arrays;

/**
 * 文件上传命令。
 */
@Getter
@Builder(toBuilder = true)
@AllArgsConstructor
public class FileUploadCmd {

    /**
     * 文件路径（COS 对象键）
     */
    private final String filePath;

    /**
     * 原始文件名
     */
    private final String originalFilename;

    /**
     * 文件 Content-Type
     */
    private final String contentType;

    /**
     * 文件大小（字节）
     */
    private final long size;

    /**
     * 文件输入流，由调用方负责关闭
     */
    private final InputStream inputStream;

    /**
     * 文件上传业务枚举
     */
    private final FileUploadBizEnum fileUploadBizEnum;

    /**
     * 用户 ID
     */
    private final Long userId;

    /**
     * 校验文件。
     */
    public void validFile() {
        if (userId == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "用户 id 不能为空");
        }
        if (StringUtils.isBlank(originalFilename)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件名不能为空");
        }
        if (fileUploadBizEnum == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件业务类型不能为空");
        }
        if (inputStream == null) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件不能为空");
        }
        // 校验头像文件
        if (fileUploadBizEnum == FileUploadBizEnum.USER_AVATAR) {
            avatarValid();
        }
        // 其他文件校验...
    }

    /**
     * 校验头像文件。
     */
    private void avatarValid() {
        // 文件后缀
        String fileSuffix = FileUtil.getSuffix(originalFilename);
        final long MAX_SIZE = 1024 * 2048L;
        if (size > MAX_SIZE) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR,
                    "文件大小不能超过 " + FileUtil.readableFileSize(MAX_SIZE)
                            + "，当前 " + FileUtil.readableFileSize(size));
        }
        if (!Arrays.asList("jpeg", "jpg", "svg", "png", "webp").contains(fileSuffix)) {
            throw new BusinessException(ResponseCode.PARAMS_ERROR, "文件类型错误");
        }
    }
}
