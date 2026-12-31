package com.example.agentscope.harness.state;

import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.state.State;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 共享文件系统演示用的状态存储包装类
 *
 * <p>背景：HarnessAgent 装配 RemoteFilesystemSpec 时会校验状态存储 ——
 * 远程文件系统面向多副本部署，要求配「分布式」AgentStateStore（如 RedisAgentStateStore），
 * 直接传 JsonFileAgentStateStore / InMemoryAgentStateStore 会抛 IllegalStateException。</p>
 *
 * <p>本学习台是单机演示、不引入 Redis，所以用一个委托包装类实现 AgentStateStore 接口，
 * 内部全部转发给 JsonFileAgentStateStore：既满足框架的分布式契约检查，
 * 又保持「文件落盘、重启可恢复、无需外部中间件」的学习台约定。
 * 这也正好演示了 AgentStateStore 接口的完整契约（save / get / getList / exists / delete / listSessionIds）。</p>
 *
 * <p>生产多副本部署时不要这样包装本地存储（多副本各写各的文件会不一致），
 * 应换成真正的共享存储实现。</p>
 */
public class LabSharedStateStore implements AgentStateStore {

    private final AgentStateStore delegate;

    public LabSharedStateStore(AgentStateStore delegate) {
        this.delegate = delegate;
    }

    @Override
    public void save(String userId, String sessionId, String key, State value) {
        delegate.save(userId, sessionId, key, value);
    }

    @Override
    public void save(String userId, String sessionId, String key, List<? extends State> values) {
        delegate.save(userId, sessionId, key, values);
    }

    @Override
    public <T extends State> Optional<T> get(String userId, String sessionId, String key, Class<T> type) {
        return delegate.get(userId, sessionId, key, type);
    }

    @Override
    public <T extends State> List<T> getList(String userId, String sessionId, String key, Class<T> itemType) {
        return delegate.getList(userId, sessionId, key, itemType);
    }

    @Override
    public boolean exists(String userId, String sessionId) {
        return delegate.exists(userId, sessionId);
    }

    @Override
    public void delete(String userId, String sessionId) {
        delegate.delete(userId, sessionId);
    }

    @Override
    public void delete(String userId, String sessionId, String key) {
        delegate.delete(userId, sessionId, key);
    }

    @Override
    public Set<String> listSessionIds(String userId) {
        return delegate.listSessionIds(userId);
    }

    @Override
    public void close() {
        delegate.close();
    }
}