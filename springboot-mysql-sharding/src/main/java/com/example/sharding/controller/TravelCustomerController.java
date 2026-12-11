package com.example.sharding.controller;

import com.example.common.result.ResultBody;
import com.example.sharding.model.dto.TravelCustomerDto;
import com.example.sharding.model.vo.TravelCustomerVo;
import com.example.sharding.service.TravelCustomerService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 客户接口 —— 数据加密场景（profile = encrypt）
 *
 * <p>重点看日志中 Logic SQL 与 Actual SQL 的列名差异（改写是「逐列替换 + 加 AS 别名」）：
 * <br>{@code where phone = ?} → {@code where phone_assisted = ?}（值被替换成 MD5 摘要）
 * <br>{@code where real_name = ?} → {@code where real_name_cipher = ?}（值被替换成 AES 密文）
 * <br>{@code select real_name} → {@code select real_name_cipher AS real_name}
 * <br>每个查询接口都是 1 行 Logic + 1 行 Actual，但返回体是明文——归并层 {@code EncryptMergedResult} 自动解密。
 * 逐条实测数据见 docs/shardingsphere-learning-guide.md §16.2。
 */
@RequestMapping(value = "/api/customer")
@RestController
public class TravelCustomerController {

    @Resource
    private TravelCustomerService travelCustomerService;

    /**
     * 新增客户：入参明文，落库自动变密文（Actual 的 INSERT 列表被补成 4 个物理列）
     *
     * <p>返回体的 {@code cipherPreview} 只有一个 {@code _note}：此时仍在事务中，而快照走的是另一个
     * 物理库连接，读不到未提交的行。要看密文请用提交后的 {@code GET /detail}。
     */
    @PostMapping("/create")
    public ResultBody<TravelCustomerVo> create(@Valid @RequestBody final TravelCustomerDto dto) {
        return ResultBody.success(travelCustomerService.create(dto));
    }

    /**
     * 按 ID 查询：返回明文 + 物理密文快照（四个 {@code *_cipher / *_assisted} 列 + {@code _source}）
     *
     * <p>快照是 {@code TravelCustomerServiceImpl#fillCipherSnapshot} 用 DriverManager 直连物理库读的，
     * 不经过驱动，所以它不会出现在 Logic/Actual 日志里，也不占用日志行数。
     */
    @GetMapping("/detail")
    public ResultBody<TravelCustomerVo> detail(@RequestParam final Long id) {
        return ResultBody.success(travelCustomerService.getById(id));
    }

    /**
     * 明文手机号等值查询（走 MD5 辅助列，推荐方式）：条件改写为 {@code phone_assisted = ?}
     */
    @GetMapping("/phone")
    public ResultBody<List<TravelCustomerVo>> listByPhone(@RequestParam final String phone) {
        return ResultBody.success(travelCustomerService.listByPhone(phone));
    }

    /**
     * 明文姓名等值查询（该列只配 cipher，没有摘要列）：条件改写为 {@code real_name_cipher = ?}
     */
    @GetMapping("/name")
    public ResultBody<List<TravelCustomerVo>> listByName(@RequestParam final String realName) {
        return ResultBody.success(travelCustomerService.listByRealName(realName));
    }

    /**
     * 查询全部客户：SELECT 列表整体被换成密文列，出参仍为明文
     */
    @GetMapping("/list")
    public ResultBody<List<TravelCustomerVo>> list() {
        return ResultBody.success(travelCustomerService.listAll());
    }

    /**
     * 反面示例：对加密列做 LIKE，说明能力边界
     *
     * <p>实测抛 {@code JpaSystemException}，内层消息为
     * {@code Column 'phone' of table 't_travel_customer' is not configured with LIKE query algorithm.}
     * （SQL Error 21005 / SQLState HY000）。拒绝发生在 {@code KernelProcessor#logSQL} 之前，
     * 所以这个请求的 Logic / Actual 日志行数都是 <b>0</b>——排查时不要指望 SQL 日志。
     */
    @GetMapping("/like-demo")
    public ResultBody<Map<String, Object>> likeDemo(@RequestParam final String prefix) {
        return ResultBody.success(travelCustomerService.unsupportedLikeDemo(prefix));
    }
}
