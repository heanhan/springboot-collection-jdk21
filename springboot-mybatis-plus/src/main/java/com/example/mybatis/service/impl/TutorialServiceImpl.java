package com.example.mybatis.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.common.exceptins.BizException;
import com.example.mybatis.config.MybatisPlusTutorialProperties;
import com.example.mybatis.entity.Article;
import com.example.mybatis.entity.Department;
import com.example.mybatis.entity.Employee;
import com.example.mybatis.entity.OperationLog;
import com.example.mybatis.entity.Product;
import com.example.mybatis.entity.Role;
import com.example.mybatis.entity.TenantAccount;
import com.example.mybatis.entity.User;
import com.example.mybatis.enums.ArticleStatus;
import com.example.mybatis.enums.EmployeeStatus;
import com.example.mybatis.mapper.ArticleMapper;
import com.example.mybatis.mapper.DepartmentMapper;
import com.example.mybatis.mapper.EmployeeMapper;
import com.example.mybatis.mapper.OperationLogMapper;
import com.example.mybatis.mapper.ProductMapper;
import com.example.mybatis.mapper.RoleMapper;
import com.example.mybatis.mapper.TenantAccountMapper;
import com.example.mybatis.mapper.UserMapper;
import com.example.mybatis.model.vo.AssignRoleVo;
import com.example.mybatis.model.vo.EmployeeSaveVo;
import com.example.mybatis.service.EmployeeService;
import com.example.mybatis.service.OperationLogService;
import com.example.mybatis.service.RoleService;
import com.example.mybatis.service.TutorialService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 教程辅助服务实现。
 *
 * <p>该类不做复杂业务，只承担“学习入口”职责：告诉学习者本项目演示了哪些能力、
 * 数据库是否连通、是否能一键初始化示例数据。</p>
 */
@Slf4j
@Service
public class TutorialServiceImpl implements TutorialService {

    private static final DateTimeFormatter MONTH_SUFFIX = DateTimeFormatter.ofPattern("yyyyMM");

    @Resource
    private MybatisPlusTutorialProperties properties;

    @Resource
    private DataSource dataSource;

    @Resource
    private DepartmentMapper departmentMapper;

    @Resource
    private EmployeeMapper employeeMapper;

    @Resource
    private RoleMapper roleMapper;

    @Resource
    private ProductMapper productMapper;

    @Resource
    private ArticleMapper articleMapper;

    @Resource
    private TenantAccountMapper tenantAccountMapper;

    @Resource
    private OperationLogMapper operationLogMapper;

    @Resource
    private UserMapper userMapper;

    @Resource
    private EmployeeService employeeService;

    @Resource
    private RoleService roleService;

    @Resource
    private OperationLogService operationLogService;

    @Override
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("module", "springboot-mybatis-plus");
        result.put("purpose", "Spring Boot + MyBatis-Plus 从入门到高阶场景学习教程");
        result.put("learningPath", List.of(
                "1. /user/*：BaseMapper、IService、QueryWrapper、分页、XML 动态 SQL",
                "2. /tutorial/**/employee/**：JSON TypeHandler、枚举入库、批量插入、RBAC 多对多",
                "3. /tutorial/**/product/**：乐观锁、条件更新、低库存分页、insertBatchSomeColumn",
                "4. /tutorial/**/order/**：主从表事务、嵌套结果、订单状态流转",
                "5. /tutorial/**/tenant/**：多租户插件",
                "6. /tutorial/**/operation-log/**：动态表名插件",
                "7. /tutorial/**/active-record/**：Active Record 模式"
        ));
        result.put("config", Map.of(
                "tenantId", properties.tenantId(),
                "dynamicTableEnabled", properties.dynamicTableEnabled(),
                "initDemoDataOnStartup", properties.initDemoDataOnStartup()
        ));
        return result;
    }

    @Override
    public Map<String, Object> checkDatabase() {
        Map<String, Object> result = new LinkedHashMap<>();
        try (Connection connection = dataSource.getConnection()) {
            result.put("connected", true);
            result.put("url", connection.getMetaData().getURL());
            result.put("product", connection.getMetaData().getDatabaseProductName());
            result.put("version", connection.getMetaData().getDatabaseProductVersion());
        } catch (Exception e) {
            result.put("connected", false);
            result.put("message", e.getMessage());
            log.warn("MyBatis-Plus 教程模块数据库连接检查失败", e);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> initDemoData() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("users", initUsers());
        result.put("departments", initDepartments());
        Long backendId = findDeptId("后端组");
        Long qaId = findDeptId("测试组");

        result.put("employees", initEmployees(backendId, qaId));
        result.put("roles", initRoles());
        result.put("products", initProducts());
        result.put("articles", initArticles());
        result.put("tenantAccounts", initTenantAccounts());
        result.put("operationLogs", initOperationLogs());
        result.put("rbac", initRbacRelations());
        return result;
    }

    @Override
    public Map<String, Object> pluginSummary() {
        Map<String, Object> plugins = new LinkedHashMap<>();
        plugins.put("TenantLineInnerInterceptor", Map.of(
                "作用", "为 mp_tenant_* 表自动追加 tenant_id 条件，适合 SaaS 多租户",
                "风险", "手写 SQL 忘加 deleted 或误把租户表排除会造成数据越权",
                "本模块开关", "mybatis-plus-tutorial.tenant-id"
        ));
        plugins.put("DynamicTableNameInnerInterceptor", Map.of(
                "作用", "把 mp_operation_log 改写为 mp_operation_log_yyyyMM，适合日志分表",
                "风险", "ThreadLocal 未清理会导致线程池串表；表名后缀必须白名单校验",
                "本模块开关", "mybatis-plus-tutorial.dynamic-table-enabled"
        ));
        plugins.put("OptimisticLockerInnerInterceptor", Map.of(
                "作用", "updateById 自动把 @Version 放入 WHERE，避免并发覆盖",
                "风险", "实体必须带 version，前端提交旧版本时需要能识别冲突",
                "本模块开关", "无需额外开关"
        ));
        plugins.put("BlockAttackInnerInterceptor", Map.of(
                "作用", "拦截无 WHERE 条件的 update/delete",
                "风险", "全表清理任务需要单独开权限或走脚本，不要绕过插件",
                "本模块开关", "无需额外开关"
        ));
        plugins.put("PaginationInnerInterceptor", Map.of(
                "作用", "自动分页，限制最大页大小",
                "风险", "深分页仍然会慢，需要用游标或条件优化",
                "本模块开关", "maxLimit=1000"
        ));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("plugins", plugins);
        result.put("orderNote", "多租户和动态表名放在分页之前，分页统计才能基于已经改写后的 SQL。");
        return result;
    }

    /**
     * 入门单表示例数据。
     *
     * <p>{@code /user/*} 用的是最初的 user 表，不属于 mp_ 系列表，之前只建表不造数，
     * 导致新手按学习路径点 {@code /user/page}、{@code /user/logicDeleteDemo} 时全是空结果，
     * 看起来像功能坏了，所以这里一并补齐。</p>
     */
    private Map<String, Object> initUsers() {
        Long firstId = ensureUser("入门甲", "男", "MP-01", "13800000001", "mp01a@example.com");
        ensureUser("入门乙", "女", "MP-01", "13800000002", "mp01b@example.com");
        ensureUser("进阶甲", "男", "MP-02", "13900000001", "mp02a@example.com");
        Long total = userMapper.selectCount(null);
        return Map.of("firstId", firstId == null ? 0 : firstId, "total", total);
    }

    private Map<String, Object> initDepartments() {
        Long rootId = ensureDept("教程研发中心", 0L, "root-leader");
        Long backendId = ensureDept("后端组", rootId, "backend-leader");
        Long qaId = ensureDept("测试组", rootId, "qa-leader");
        return Map.of("createdOrExisting", List.of(rootId, backendId, qaId));
    }

    private Map<String, Object> initEmployees(Long backendId, Long qaId) {
        Employee zhang = ensureEmployee("EMP001", "张三", backendId, new BigDecimal("18000.00"), EmployeeStatus.ON_JOB,
                Map.of("skill", "MyBatis-Plus", "years", 5));
        Employee li = ensureEmployee("EMP002", "李四", qaId, new BigDecimal("12000.00"), EmployeeStatus.PROBATION,
                Map.of("skill", "JUnit", "years", 2));
        List<EmployeeSaveVo> batchList = List.of(
                employeeSaveVo("EMP101", "王五", backendId, new BigDecimal("15000.00"), EmployeeStatus.ON_JOB,
                        Map.of("source", "insertBatchSomeColumn")),
                employeeSaveVo("EMP102", "赵六", qaId, new BigDecimal("11000.00"), EmployeeStatus.PROBATION,
                        Map.of("source", "insertBatchSomeColumn"))
        );
        int batchCount = batchList.stream()
                .filter(vo -> findEmployeeByNo(vo.getEmpNo()) == null)
                .mapToInt(vo -> employeeService.batchInsertBySqlInjector(List.of(vo)))
                .sum();
        return Map.of("EMP001", zhang.getId(), "EMP002", li.getId(), "batchInserted", batchCount);
    }

    private Map<String, Object> initRoles() {
        Long devRoleId = ensureRole("dev", "开发工程师");
        Long qaRoleId = ensureRole("qa", "测试工程师");
        return Map.of("dev", devRoleId, "qa", qaRoleId);
    }

    private Map<String, Object> initRbacRelations() {
        Employee zhang = findEmployeeByNo("EMP001");
        Employee li = findEmployeeByNo("EMP002");
        Role dev = findRoleByCode("dev");
        Role qa = findRoleByCode("qa");
        if (zhang != null && dev != null) {
            AssignRoleVo vo = new AssignRoleVo();
            vo.setEmployeeId(zhang.getId());
            vo.setRoleIds(List.of(dev.getId()));
            employeeService.assignRoles(vo);
        }
        if (li != null && qa != null) {
            AssignRoleVo vo = new AssignRoleVo();
            vo.setEmployeeId(li.getId());
            vo.setRoleIds(List.of(qa.getId()));
            employeeService.assignRoles(vo);
        }
        return Map.of("assigned", true);
    }

    private Map<String, Object> initProducts() {
        Long keyboardId = ensureProduct("P001", "机械键盘", new BigDecimal("399.00"), 5, List.of("电子", "外设"));
        Long mouseId = ensureProduct("P002", "无线鼠标", new BigDecimal("99.00"), 20, List.of("电子", "外设"));
        Long monitorId = ensureProduct("P003", "显示器", new BigDecimal("1299.00"), 2, List.of("电子", "显示"));
        return Map.of("P001", keyboardId, "P002", mouseId, "P003", monitorId);
    }

    private Map<String, Object> initArticles() {
        Employee zhang = findEmployeeByNo("EMP001");
        Long authorId = zhang == null ? 1L : zhang.getId();
        Long draftId = ensureArticle("MyBatis-Plus 入门笔记", authorId, ArticleStatus.DRAFT);
        Long publishedId = ensureArticle("MyBatis-Plus 分页插件学习", authorId, ArticleStatus.PUBLISHED);
        return Map.of("draft", draftId, "published", publishedId);
    }

    private Map<String, Object> initTenantAccounts() {
        Long a1 = ensureTenantAccount("T-A001", "租户账号一");
        Long a2 = ensureTenantAccount("T-A002", "租户账号二");
        return Map.of("a1", a1, "a2", a2);
    }

    private Map<String, Object> initOperationLogs() {
        Long insertedId = null;
        // 日志表按“只补第一条”处理，否则反复点初始化会不断累加，和其他 ensureXxx 的幂等语义不一致
        if (operationLogMapper.selectCount(null) == 0) {
            OperationLog base = new OperationLog();
            base.setOperationModule("tutorial");
            base.setOperationType("init");
            base.setOperationDetail("初始化学习数据");
            base.setOperator("system");
            base.setOperationTime(LocalDateTime.now());
            base.setVersion(0);
            base.setDeleted(0);
            base.setCreateTime(LocalDateTime.now());
            base.setUpdateTime(LocalDateTime.now());
            base.setCreateBy("tutorial");
            base.setUpdateBy("tutorial");
            operationLogMapper.insert(base);
            insertedId = base.getId();
        }
        String suffix = YearMonth.now().format(MONTH_SUFFIX);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("baseInserted", insertedId);
        result.put("dynamicSuffix", suffix);
        result.put("dynamicNote", "如需演示分表写入，请先创建 mp_operation_log_" + suffix + " 表，再调用动态表名接口。");
        return result;
    }


    private Long ensureUser(String username, String sex, String className, String phone, String email) {
        User existing = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("limit 1"));
        if (existing != null) {
            return existing.getId();
        }
        User user = new User();
        user.setUsername(username);
        user.setSex(sex);
        user.setClassName(className);
        user.setPhone(phone);
        user.setEmail(email);
        user.setPassword("123456");
        user.setDeleted(0);
        userMapper.insert(user);
        return user.getId();
    }

    private Long ensureDept(String name, Long parentId, String leader) {
        Department existing = departmentMapper.selectOne(new LambdaQueryWrapper<Department>()
                .eq(Department::getDeptName, name)
                .last("limit 1"));
        if (existing != null) {
            return existing.getId();
        }
        Department department = new Department();
        department.setDeptName(name);
        department.setParentId(parentId);
        department.setLeader(leader);
        department.setVersion(0);
        departmentMapper.insert(department);
        return department.getId();
    }

    private Long findDeptId(String name) {
        Department department = departmentMapper.selectOne(new LambdaQueryWrapper<Department>()
                .eq(Department::getDeptName, name)
                .last("limit 1"));
        return department == null ? null : department.getId();
    }

    private Employee ensureEmployee(String empNo, String name, Long deptId, BigDecimal salary,
                                    EmployeeStatus status, Map<String, Object> extraInfo) {
        Employee existing = findEmployeeByNo(empNo);
        if (existing != null) {
            return existing;
        }
        Employee employee = new Employee();
        employee.setEmpNo(empNo);
        employee.setName(name);
        employee.setDeptId(deptId);
        employee.setSalary(salary);
        employee.setStatus(status);
        employee.setExtraInfo(extraInfo);
        employee.setVersion(0);
        employeeMapper.insert(employee);
        return employee;
    }

    private Employee findEmployeeByNo(String empNo) {
        return employeeMapper.selectOne(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getEmpNo, empNo)
                .last("limit 1"));
    }

    private EmployeeSaveVo employeeSaveVo(String empNo, String name, Long deptId, BigDecimal salary,
                                          EmployeeStatus status, Map<String, Object> extraInfo) {
        EmployeeSaveVo vo = new EmployeeSaveVo();
        vo.setEmpNo(empNo);
        vo.setName(name);
        vo.setDeptId(deptId);
        vo.setSalary(salary);
        vo.setStatus(status);
        vo.setExtraInfo(extraInfo);
        return vo;
    }

    private Long ensureRole(String code, String name) {
        Role existing = findRoleByCode(code);
        if (existing != null) {
            return existing.getId();
        }
        Role role = new Role();
        role.setRoleCode(code);
        role.setRoleName(name);
        role.setVersion(0);
        roleMapper.insert(role);
        return role.getId();
    }

    private Role findRoleByCode(String code) {
        return roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleCode, code)
                .last("limit 1"));
    }

    private Long ensureProduct(String code, String name, BigDecimal price, Integer stock, List<String> tags) {
        Product existing = productMapper.selectOne(new LambdaQueryWrapper<Product>()
                .eq(Product::getProductCode, code)
                .last("limit 1"));
        if (existing != null) {
            return existing.getId();
        }
        Product product = new Product();
        product.setProductCode(code);
        product.setProductName(name);
        product.setPrice(price);
        product.setStock(stock);
        product.setTags(tags);
        product.setVersion(0);
        productMapper.insert(product);
        return product.getId();
    }

    private Long ensureArticle(String title, Long authorId, ArticleStatus status) {
        Article existing = articleMapper.selectOne(new LambdaQueryWrapper<Article>()
                .eq(Article::getTitle, title)
                .last("limit 1"));
        if (existing != null) {
            return existing.getId();
        }
        Article article = new Article();
        article.setTitle(title);
        article.setContent("这是 MyBatis-Plus 学习示例内容：" + title);
        article.setAuthorId(authorId);
        article.setStatus(status);
        article.setViewCount(0);
        article.setVersion(0);
        article.setDeleted(0);
        article.setCreateTime(LocalDateTime.now());
        article.setUpdateTime(LocalDateTime.now());
        articleMapper.insert(article);
        return article.getId();
    }

    private Long ensureTenantAccount(String accountNo, String accountName) {
        TenantAccount existing = tenantAccountMapper.selectOne(new LambdaQueryWrapper<TenantAccount>()
                .eq(TenantAccount::getAccountNo, accountNo)
                .last("limit 1"));
        if (existing != null) {
            return existing.getId();
        }
        TenantAccount account = new TenantAccount();
        account.setTenantId(properties.tenantId());
        account.setAccountNo(accountNo);
        account.setAccountName(accountName);
        account.setVersion(0);
        tenantAccountMapper.insert(account);
        return account.getId();
    }
}
