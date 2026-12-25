package com.example.validation.common.groups;

/**
 * 分组校验标记接口 —— 新增场景。
 * <p>
 * Jakarta Validation 的分组（groups）机制：用一个空接口当作"标签"，
 * 把校验注解绑定到该标签上，再由 {@code @Validated(Xxx.class)} 决定本次只触发哪些标签的校验。
 * 典型用途：同一个 VO 复用于新增/修改/查询，但各场景的必填规则不同
 * （例如新增时 id 必须为空、修改时 id 必填）。
 * </p>
 *
 * @see Create
 * @see Update
 * @see Query
 */
public interface Create {
}
