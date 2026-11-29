package com.example.portal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.portal.entity.PortalAuditLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PortalAuditLogMapper extends BaseMapper<PortalAuditLog> {
}
