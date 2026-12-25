package com.example.portal.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 公告新增/更新入参。
 */
@Data
public class AnnouncementSaveRequest {

    /** 更新时必填，新增时留空 */
    private Long id;

    @NotBlank(message = "公告标题不能为空")
    @Size(max = 200, message = "公告标题长度不能超过200")
    private String title;

    @NotBlank(message = "公告内容不能为空")
    @Size(max = 5000, message = "公告内容长度不能超过5000")
    private String content;

    private String type;

    private String level;

    private Integer status;

    private Integer pinned;

    private LocalDateTime publishTime;

    private LocalDateTime expireTime;
}
