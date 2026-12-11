package com.example.sharding.service.impl;

import com.example.common.exceptins.BizException;
import com.example.common.utils.Snowflake;
import com.example.sharding.dao.TravelDao;
import com.example.sharding.entity.Travel;
import com.example.sharding.enums.TravelStatus;
import com.example.sharding.model.dto.TravelDto;
import com.example.sharding.model.vo.TravelVo;
import com.example.sharding.service.TravelService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 旅游产品服务实现（广播表）
 */
@Slf4j
@Service
public class TravelServiceImpl implements TravelService {

    /**
     * 演示线路的固定主键起点：订单种子数据写死 travel_id=1，这里必须能关联上
     */
    private static final long DEMO_TRAVEL_ID_BEGIN = 1L;

    /**
     * 应用侧雪花 ID 生成器
     *
     * <p>广播表不能用数据库自增（两个分片库各自取号会得到不同 ID），也不能用 ShardingSphere 的
     * keyGenerateStrategy（该配置只属于 !SHARDING 规则）。这里用 springboot-common 已有的雪花工具，
     * 单实例内递增唯一；多实例部署时需为每个实例配置不同的 workerId / dataCenterId。
     */
    private final Snowflake snowflake = new Snowflake();

    @Resource
    private TravelDao travelDao;

    @Override
    public List<TravelVo> listAll() {
        List<Travel> entities = travelDao.findAll();
        List<TravelVo> result = new ArrayList<TravelVo>();
        for (Travel each : entities) {
            result.add(toVo(each));
        }
        return result;
    }

    @Override
    public TravelVo getById(final Long id) {
        Travel entity = travelDao.findById(id).orElse(null);
        if (null == entity) {
            throw new BizException("旅游线路不存在，id=" + id);
        }
        return toVo(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelVo save(final TravelDto dto) {
        Travel entity = new Travel();
        // 主键由应用侧生成，保证两个分片库写入的是同一个 ID
        entity.setId(snowflake.nextId());
        entity.setTravelName(dto.getTravelName());
        entity.setDestination(dto.getDestination());
        entity.setDays(dto.getDays());
        entity.setPrice(dto.getPrice());
        entity.setStatus(null == dto.getStatus() ? TravelStatus.ON_SALE.name() : dto.getStatus());
        entity.setIsDeleted(Boolean.FALSE);
        Travel saved = travelDao.save(entity);
        log.info("新增广播表记录，逻辑表 t_travel，实际会向 ds_0 与 ds_1 各下发一条 INSERT，id={}", saved.getId());
        return toVo(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TravelVo update(final TravelDto dto) {
        if (null == dto.getId()) {
            throw new BizException("修改时产品 ID 不能为空");
        }
        Travel entity = travelDao.findById(dto.getId()).orElse(null);
        if (null == entity) {
            throw new BizException("旅游线路不存在，id=" + dto.getId());
        }
        entity.setTravelName(dto.getTravelName());
        entity.setDestination(dto.getDestination());
        entity.setDays(dto.getDays());
        entity.setPrice(dto.getPrice());
        if (null != dto.getStatus()) {
            entity.setStatus(dto.getStatus());
        }
        return toVo(travelDao.save(entity));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(final Long id) {
        Travel entity = travelDao.findById(id).orElse(null);
        if (null == entity) {
            throw new BizException("旅游线路不存在，id=" + id);
        }
        travelDao.delete(entity);
    }

    @Override
    public long count() {
        return travelDao.count();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<TravelVo> seedDemoTravels() {
        List<TravelVo> result = new ArrayList<TravelVo>();
        String[] names = new String[]{"丽江玉龙雪山 5 日", "三亚亚龙湾 4 日", "成都稻城亚丁 7 日"};
        String[] destinations = new String[]{"丽江", "三亚", "成都"};
        int[] days = new int[]{5, 4, 7};
        String[] prices = new String[]{"4280.00", "3180.00", "5680.00"};
        for (int index = 0; index < names.length; index++) {
            long id = DEMO_TRAVEL_ID_BEGIN + index;
            // 幂等：已存在就跳过，重复调用不会产生第二条
            if (travelDao.existsById(id)) {
                result.add(toVo(travelDao.findById(id).get()));
                continue;
            }
            Travel entity = new Travel();
            // 广播表不能用数据库自增（两个库各自取号会得到不同 ID），这里显式指定固定 ID
            entity.setId(id);
            entity.setTravelName(names[index]);
            entity.setDestination(destinations[index]);
            entity.setDays(days[index]);
            entity.setPrice(new BigDecimal(prices[index]));
            entity.setStatus(TravelStatus.ON_SALE.name());
            entity.setIsDeleted(Boolean.FALSE);
            Travel saved = travelDao.save(entity);
            result.add(toVo(saved));
            log.info("广播表插入线路 id={}，同一条 INSERT 会下发到 ds_0 与 ds_1 各一次", saved.getId());
        }
        return result;
    }

    /**
     * 实体转出参
     */
    private TravelVo toVo(final Travel entity) {
        TravelVo vo = new TravelVo();
        vo.setId(entity.getId());
        vo.setTravelName(entity.getTravelName());
        vo.setDestination(entity.getDestination());
        vo.setDays(entity.getDays());
        vo.setPrice(entity.getPrice());
        vo.setStatus(entity.getStatus());
        vo.setCreatedTime(entity.getCreatedTime());
        vo.setLastModifiedTime(entity.getLastModifiedTime());
        return vo;
    }
}
