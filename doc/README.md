# 项目公共文档（doc）

服务器级 / 跨模块的公共文档放这里；**模块自身**的上手文档仍在各模块根目录的 `README.md`（自包含：技术栈、账号、初始化、启动、接口示例）。

| 文档 | 内容 | 适合谁 |
| --- | --- | --- |
| [middleware-usage.md](middleware-usage.md) | 中间件使用：连接地址与账号、各模块 yml 配置示例、命令行验证、服务管理速查、主/备实例切换 | 写业务代码、联调排错 |
| [middleware-deployment.md](middleware-deployment.md) | 中间件部署：172.16.75.105（Debian 12 ARM64）从零安装 / 重装全部中间件的可复现步骤、下载镜像、systemd、踩坑记录、内存与常驻策略 | 运维环境、重装虚拟机 |
| [elk-guide.md](elk-guide.md) | ELK 新手学习指南：概念→Kibana 上手→ES 实操（示例已实测）→日志链路→配置解读→grok/多行合并→Spring Boot 日志接入→FAQ | 新手从零学 ELK |

## 快速入口

- 开发虚拟机：`172.16.75.105`（MySQL 3306 / Redis 6379 / Nacos 8848 / MinIO 9000 / MongoDB 27017 / ES 9200 / Kibana 5601 / Logstash 5044 / Filebeat 常驻；RocketMQ 9876 按需启动）
- 项目约定（配置字面量、禁测试代码等）：[../AGENTS.md](../AGENTS.md)
- 模块总览与端口表：[../README.md](../README.md)
- ELK 从零学习：[elk-guide.md](elk-guide.md)（新手向完整教程）
- 可复现安装脚本（服务器端）：`/opt/packages/mw-install.sh`（基础四件）、`/opt/packages/mw-elk.sh`（Kibana/Logstash/Filebeat）