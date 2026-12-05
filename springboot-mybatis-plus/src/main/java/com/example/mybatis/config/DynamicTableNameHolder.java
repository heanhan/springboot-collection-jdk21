package com.example.mybatis.config;

/**
 * 动态表名线程上下文。
 *
 * <p>对象存储、日志、账单等场景常见“一张逻辑表拆成多张物理表”的需求，例如：
 * {@code mp_operation_log_202611}、{@code mp_operation_log_202612}。</p>
 *
 * <p>这里用 ThreadLocal 保存当前请求要访问的月份后缀，MyBatis-Plus 的
 * {@code DynamicTableNameInnerInterceptor} 在拼 SQL 时读取它。生产环境要注意：</p>
 * <ul>
 *     <li>线程池场景必须在 {@code finally} 中调用 {@link #clear()}，否则会污染下一个请求。</li>
 *     <li>异步线程不会自动继承 ThreadLocal，需要显式传递。</li>
 *     <li>表名不能直接来自未校验的用户输入，本示例只接受 {@code yyyyMM}。</li>
 * </ul>
 */
public final class DynamicTableNameHolder {

    private static final ThreadLocal<String> TABLE_SUFFIX = new ThreadLocal<>();

    private DynamicTableNameHolder() {
    }

    /**
     * 设置当前线程访问动态表时使用的后缀，例如 202612。
     */
    public static void set(String suffix) {
        TABLE_SUFFIX.set(suffix);
    }

    /**
     * 读取当前线程的后缀；没有设置时返回 null，表示使用默认逻辑表。
     */
    public static String get() {
        return TABLE_SUFFIX.get();
    }

    /**
     * 请求结束后必须清理，避免线程复用导致串表。
     */
    public static void clear() {
        TABLE_SUFFIX.remove();
    }
}
