package com.example.validation.model.vo;

import com.example.validation.common.groups.Create;
import com.example.validation.common.groups.Query;
import com.example.validation.common.groups.Update;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 分组校验示范对象。
 * <p>
 * 同一个 VO 复用于新增/修改/查询，但每个场景需要校验的字段不同，通过给注解指定
 * {@code groups} 并用 {@code @Validated(XxxGroup.class)} 选择触发哪一组：
 * <ul>
 *   <li>id：新增时必须为 {@code null}（{@link Create}），修改时必须非空（{@link Update}）</li>
 *   <li>name：新增、修改必填；查询时作为可选过滤条件不校验</li>
 *   <li>age：属于 {@link Default} 之外单独分组，用于演示"未指定分组则不校验"</li>
 * </ul>
 * 注意：当接口写 {@code @Validated(Create.class)} 时，只有 groups 含 Create 的注解才会执行；
 * 不带 groups（即 Default 组）的注解不会执行，除非写成 {@code @Validated({Create.class, Default.class})}。
 * </p>
 */
@Data
@Accessors(chain = true)
public class GroupUserVo {

    /** 新增时禁止传 id（必须为空） */
    @Null(groups = Create.class, message = "新增时 id 必须为空")
    /** 修改时 id 必填 */
    @NotNull(groups = Update.class, message = "修改时 id 不能为空")
    private Long id;

    /** 新增、修改时姓名必填 */
    @NotBlank(groups = {Create.class, Update.class}, message = "姓名不能为空")
    @Size(groups = {Create.class, Update.class}, min = 2, max = 20, message = "姓名长度需在 2-20 之间")
    private String name;

    /** 仅在查询分组下校验：查询时 id 必填，其余场景不校验 */
    @NotNull(groups = Query.class, message = "查询时 id 不能为空")
    private Long queryId;

    /** 未指定分组（属于 Default 组），只有不传分组或显式加 Default.class 时才校验 */
    @Min(value = 0, message = "年龄不能为负")
    private Integer age;
}
