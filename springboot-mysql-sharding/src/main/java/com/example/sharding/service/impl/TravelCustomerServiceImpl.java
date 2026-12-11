package com.example.sharding.service.impl;

import com.example.common.exceptins.BizException;
import com.example.sharding.dao.TravelCustomerDao;
import com.example.sharding.entity.TravelCustomer;
import com.example.sharding.model.dto.TravelCustomerDto;
import com.example.sharding.model.vo.TravelCustomerVo;
import com.example.sharding.service.TravelCustomerService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 客户服务实现（数据加密）
 *
 * <p>业务代码里看到的永远是明文逻辑列（realName / phone / idCard），加解密由 ShardingSphere 在
 * SQL 改写与结果归并阶段完成，因此本类<b>没有任何一行加密代码</b>——这正是「透明加密」的含义。
 */
@Slf4j
@Service
public class TravelCustomerServiceImpl implements TravelCustomerService {

    /**
     * 物理密文列，仅用于「验证库里没有明文」的原生查询
     */
    private static final String[] CIPHER_COLUMNS = new String[]{"real_name_cipher", "phone_cipher", "phone_assisted", "id_card_cipher"};

    /**
     * 读取物理列的 SQL —— <b>只能用直连物理库的 JDBC 连接执行</b>。
     *
     * <p>为什么不能走 ShardingSphere 数据源？加密规则的逻辑元数据只暴露明文列（real_name / phone / id_card），
     * {@code *_cipher} 与 {@code *_assisted} 属于框架内部列，应用侧不可见。用驱动连接查它们会在 SQL 绑定阶段
     * 抛 {@code org.apache.shardingsphere.infra.exception.kernel.metadata.ColumnNotFoundException}，
     * 文案是「Unknown column 'real_name_cipher' in 'field list'.」——长得和 MySQL 1054 一模一样，
     * 很容易误判成建表脚本没跑对（实测见 docs/shardingsphere-learning-guide.md 的踩坑记录）。
     */
    private static final String CIPHER_SNAPSHOT_SQL =
            "select real_name_cipher, phone_cipher, phone_assisted, id_card_cipher from t_travel_customer where id = ?";

    /**
     * 直连物理库的配置项，见 application-encrypt.yml 的 tutorial.encrypt 段
     */
    private static final String JDBC_URL_KEY = "tutorial.encrypt.jdbc-url";

    private static final String USERNAME_KEY = "tutorial.encrypt.username";

    private static final String PASSWORD_KEY = "tutorial.encrypt.password";

    @Resource
    private TravelCustomerDao travelCustomerDao;

    @Resource
    private Environment environment;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelCustomerVo create(final TravelCustomerDto dto) {
        TravelCustomer entity = new TravelCustomer();
        entity.setRealName(dto.getRealName());
        entity.setPhone(dto.getPhone());
        entity.setIdCard(dto.getIdCard());
        entity.setPreferDestination(dto.getPreferDestination());
        entity.setIsDeleted(Boolean.FALSE);
        TravelCustomer saved = travelCustomerDao.save(entity);
        log.info("新增客户 id={}：入参手机号 {}，落库为 phone_cipher 密文 + phone_assisted 摘要，明文不落库",
                saved.getId(), mask(dto.getPhone()));
        TravelCustomerVo vo = getById(saved.getId());
        if (vo.getCipherPreview().isEmpty()) {
            vo.getCipherPreview().put("_note", "密文快照为空是正常的：create 仍处于事务中，而快照走的是另一个物理库连接，"
                    + "读不到本事务未提交的行。事务提交后再调 GET /api/customer/detail?id=" + saved.getId() + " 就能看到密文");
        }
        return vo;
    }

    @Override
    public TravelCustomerVo getById(final Long id) {
        TravelCustomer entity = travelCustomerDao.findById(id).orElse(null);
        if (null == entity) {
            throw new BizException("客户不存在，id=" + id);
        }
        TravelCustomerVo vo = toVo(entity);
        fillCipherSnapshot(vo, id);
        return vo;
    }

    @Override
    public List<TravelCustomerVo> listByPhone(final String phone) {
        List<TravelCustomerVo> result = toVoList(travelCustomerDao.findByPhone(phone));
        log.info("按明文手机号等值查询返回 {} 行；Logic SQL 是 where phone = ?，Actual SQL 被改写为 where phone_assisted = ?（MD5 摘要值）",
                result.size());
        return result;
    }

    @Override
    public List<TravelCustomerVo> listByRealName(final String realName) {
        List<TravelCustomerVo> result = toVoList(travelCustomerDao.findByRealName(realName));
        log.info("按明文姓名等值查询返回 {} 行；条件被改写为 real_name_cipher = AES(明文)", result.size());
        return result;
    }

    @Override
    public List<TravelCustomerVo> listAll() {
        return toVoList(travelCustomerDao.findAll());
    }

    @Override
    public Map<String, Object> unsupportedLikeDemo(final String prefix) {
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("查询条件", "phone like '" + prefix + "%'");
        try {
            List<TravelCustomer> entities = travelCustomerDao.findByPhoneStartingWith(prefix);
            result.put("返回行数", entities.size());
            result.put("结论", entities.isEmpty()
                    ? "查不到数据：条件被改写到密文列上，密文是 Base64 串，前缀 '138' 不可能匹配 —— 加密列不支持模糊查询"
                    : "意外命中，请检查 encrypt-rule.yaml 的列配置");
        } catch (Exception e) {
            // 5.5.3 实测：改写阶段就拒绝了（错误码 21005 / SQLState HY000），因此日志里连 Logic SQL 都不会出现
            result.put("返回行数", -1);
            result.put("异常", e.getClass().getSimpleName() + ": " + rootMessage(e));
            result.put("结论", "框架在 SQL 改写阶段直接拒绝：加密列只支持等值查询，LIKE 需要额外配置 LIKE 查询算法；"
                    + "抛错发生在 Logic SQL 打印之前，所以日志里看不到这条语句的 Logic/Actual SQL");
        }
        result.put("建议", "需要模糊检索时，另建明文脱敏索引列（如手机号前 3 位明文 + 后 4 位明文）或使用支持密文检索的算法");
        return result;
    }

    /**
     * 取最内层异常信息：JPA 会把 JDBC/框架异常包成 JpaSystemException，学习时真正有用的是最里层那句
     */
    private String rootMessage(final Throwable throwable) {
        Throwable cause = throwable;
        while (null != cause.getCause() && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }

    /**
     * 直连物理库读取密文列，填充到出参。必须绕开 ShardingSphere 驱动，原因见 CIPHER_SNAPSHOT_SQL 的注释
     */
    private void fillCipherSnapshot(final TravelCustomerVo vo, final Long id) {
        try (Connection connection = DriverManager.getConnection(environment.getProperty(JDBC_URL_KEY),
                environment.getProperty(USERNAME_KEY), environment.getProperty(PASSWORD_KEY));
             PreparedStatement statement = connection.prepareStatement(CIPHER_SNAPSHOT_SQL)) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                for (int i = 0; i < CIPHER_COLUMNS.length; i++) {
                    vo.getCipherPreview().put(CIPHER_COLUMNS[i], rs.getString(i + 1));
                }
                vo.getCipherPreview().put("_source", "直连物理库读取（配置项 tutorial.encrypt.jdbc-url），不走 ShardingSphere 数据源");
            }
        } catch (Exception e) {
            // 读取失败不影响主流程，把原因透出便于对照配置与建表脚本
            vo.getCipherPreview().put("_error", e.getClass().getSimpleName() + ": " + e.getMessage());
            log.warn("直连物理库读取密文列失败：{}", e.getMessage());
        }
    }

    /**
     * 手机号脱敏，避免日志出现完整明文
     */
    private String mask(final String phone) {
        if (null == phone || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 实体转出参
     */
    private TravelCustomerVo toVo(final TravelCustomer entity) {
        TravelCustomerVo vo = new TravelCustomerVo();
        vo.setId(entity.getId());
        vo.setRealName(entity.getRealName());
        vo.setPhone(entity.getPhone());
        vo.setIdCard(entity.getIdCard());
        vo.setPreferDestination(entity.getPreferDestination());
        return vo;
    }

    /**
     * 列表转VO
     */
    private List<TravelCustomerVo> toVoList(final List<TravelCustomer> entities) {
        List<TravelCustomerVo> result = new ArrayList<TravelCustomerVo>();
        for (TravelCustomer each : entities) {
            result.add(toVo(each));
        }
        return result;
    }
}
