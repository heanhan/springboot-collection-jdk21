package com.example.oauth.oauth2;

import com.alibaba.fastjson2.JSONObject;
import com.example.oauth.common.util.AtomicRedisOps;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 授权码服务（Redis 存储）
 * <p>
 * key 为 oauth:code:{code}，值为 {@link OAuthCodeInfo} 的 JSON 串，
 * TTL 由 oauth.code-expire 控制（默认 60 秒）；换取令牌时原子「读取并删除」，保证授权码只能被使用一次。
 */
@Slf4j
@Service
public class OAuthCodeService {

    private static final String CODE_KEY_PREFIX = "oauth:code:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final OAuthProperties oauthProperties;

    public OAuthCodeService(RedisTemplate<String, Object> redisTemplate, OAuthProperties oauthProperties) {
        this.redisTemplate = redisTemplate;
        this.oauthProperties = oauthProperties;
    }

    /**
     * 生成一次性授权码并存储到 Redis
     *
     * @param userId        授权用户 ID
     * @param clientId      客户端标识
     * @param redirectUri   授权时校验通过的回调地址
     * @param scope         授权范围（空格分隔）
     * @param codeChallenge PKCE 挑战值（可空）
     * @param nonce         OIDC nonce（可空）
     * @return 授权码
     */
    public String createCode(Long userId, String clientId, String redirectUri, String scope, String codeChallenge, String nonce) {
        String code = UUID.randomUUID().toString().replace("-", "");
        OAuthCodeInfo info = new OAuthCodeInfo();
        info.setCode(code);
        info.setUserId(userId);
        info.setClientId(clientId);
        info.setRedirectUri(redirectUri);
        info.setScope(scope);
        info.setCodeChallenge(codeChallenge);
        if (StringUtils.hasText(codeChallenge)) {
            info.setCodeChallengeMethod("S256");
        }
        info.setNonce(nonce);
        redisTemplate.opsForValue().set(CODE_KEY_PREFIX + code, JSONObject.toJSONString(info),
                oauthProperties.getCodeExpire(), TimeUnit.SECONDS);
        log.info("用户 [{}] 为客户端 [{}] 生成授权码，有效期 {} 秒", userId, clientId, oauthProperties.getCodeExpire());
        return code;
    }

    /**
     * 消费授权码（原子读取并删除，保证一次性；并发重放时只有一个请求能拿到值）
     *
     * @param code 授权码
     * @return 授权码携带信息，不存在或已被使用返回 null
     */
    public OAuthCodeInfo consumeCode(String code) {
        if (!StringUtils.hasText(code)) {
            return null;
        }
        String key = CODE_KEY_PREFIX + code;
        Object stored = AtomicRedisOps.getAndDelete(redisTemplate, key);
        if (stored == null) {
            return null;
        }
        return JSONObject.parseObject(stored.toString(), OAuthCodeInfo.class);
    }
}