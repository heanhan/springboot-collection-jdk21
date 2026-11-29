package com.example.oauth.common.util;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.Collections;

/**
 * Redis 原子操作工具
 * <p>
 * 「读取并删除」在 Lua 脚本中一次执行（GET + DEL 原子完成），用于授权码、刷新令牌等
 * 一次性凭证的消费：若先 GET 再 DEL，两个并发请求可能同时读到同一份数据，造成重复使用。
 * 不依赖 Redis 6.2 才有的 GETDEL 命令，兼容更低版本。
 */
public final class AtomicRedisOps {

    /** 读到值则立即删除并返回原值；key 不存在时返回 nil */
    private static final String GET_AND_DELETE_SCRIPT =
            "local v = redis.call('GET', KEYS[1]); if v then redis.call('DEL', KEYS[1]) end; return v";

    private static final DefaultRedisScript<String> GET_AND_DELETE =
            new DefaultRedisScript<>(GET_AND_DELETE_SCRIPT, String.class);

    private AtomicRedisOps() {
    }

    /**
     * 原子读取并删除 key 的值（返回值按 RedisTemplate 的值序列化器反序列化，与 opsForValue().get() 一致）
     *
     * @param redisTemplate Redis 模板
     * @param key           键
     * @return 删除前的值，key 不存在时返回 null
     */
    public static Object getAndDelete(RedisTemplate<String, Object> redisTemplate, String key) {
        return redisTemplate.execute(GET_AND_DELETE, Collections.singletonList(key));
    }
}
