package com.example.portal.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 应用访问（SSO 免登）返回结果。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class VisitResponse {

    private String launchUrl;

    private String ticket;

    private long expiresIn;
}
