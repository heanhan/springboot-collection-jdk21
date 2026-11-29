package com.example.oauth.repository;

import com.example.oauth.entity.OAuthApproval;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * OAuth 用户授权记录 Repository（同意页授权记忆）
 */
@Repository
public interface OAuthApprovalRepository extends JpaRepository<OAuthApproval, Long> {

    /** 按用户与客户端查询授权记录 */
    OAuthApproval findByUserIdAndClientId(Long userId, String clientId);
}
