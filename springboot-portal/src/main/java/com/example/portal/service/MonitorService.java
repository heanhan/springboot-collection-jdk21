package com.example.portal.service;

import com.example.portal.model.vo.ServiceHealth;

import java.util.List;

/**
 * 运行监控服务：探测数据库、Redis、OAuth、网关等依赖的可用性。
 */
public interface MonitorService {

    List<ServiceHealth> coreHealth();

    List<ServiceHealth> services();
}
