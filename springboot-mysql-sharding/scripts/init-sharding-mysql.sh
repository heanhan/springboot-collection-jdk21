#!/usr/bin/env bash
# =====================================================================================
# ShardingSphere 学习案例：MySQL 库表初始化脚本
#
# 作用：把 src/main/resources/sql 下的建表脚本执行到目标 MySQL 实例，并输出验证结果。
#       脚本是幂等的（DDL 全部 IF NOT EXISTS + INSERT IGNORE），重复执行只会跳过，不会删数据。
#
# 用法：
#   bash scripts/init-sharding-mysql.sh                 # 初始化全部 5 个场景 + 灌读写分离演示数据
#   bash scripts/init-sharding-mysql.sh --only schema    # 只建库建表
#   bash scripts/init-sharding-mysql.sh --host 172.16.75.105 --port 3306 --user root
#   SHARDING_MYSQL_PASSWORD=xxx bash scripts/init-sharding-mysql.sh
#   bash scripts/init-sharding-mysql.sh --check          # 只检查连通性与表是否齐全，不做任何写入
#
# 说明：本模块的 5 个场景各自连一套独立库（见 sharding/*.yaml），全部由本脚本一次建齐。
#       密码优先级：--password 参数 > 环境变量 SHARDING_MYSQL_PASSWORD > 下方默认值。
#       默认值是本机开发虚拟机（172.16.75.105）的开发库口令，与各规则 YAML 中已有的本地
#       开发凭据一致；生产环境请始终用环境变量覆盖，不要把真实口令写进仓库。
# =====================================================================================
set -euo pipefail

MYSQL_HOST="172.16.75.105"
MYSQL_PORT="3306"
MYSQL_USER="root"
MYSQL_PASSWORD="abcd@123456"
MODE="all"

while (($#)); do
  case "$1" in
    --host) MYSQL_HOST="${2:?缺少主机地址}"; shift 2 ;;
    --port) MYSQL_PORT="${2:?缺少端口}"; shift 2 ;;
    --user) MYSQL_USER="${2:?缺少用户名}"; shift 2 ;;
    --password) MYSQL_PASSWORD="${2:?缺少密码}"; shift 2 ;;
    --only) MODE="${2:?缺少模式（schema|seed|all）}"; shift 2 ;;
    --check) MODE="check"; shift ;;
    --help)
      sed -n '2,17p' "$0"
      exit 0 ;;
    *) printf '未知参数: %s\n' "$1" >&2; exit 2 ;;
  esac
done

[[ -n "${SHARDING_MYSQL_PASSWORD:-}" ]] && MYSQL_PASSWORD="${SHARDING_MYSQL_PASSWORD}"

# 脚本在 scripts/ 下，SQL 在 src/main/resources/sql 下，因此以脚本所在目录的上级作为模块根目录
MODULE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SQL_DIR="${MODULE_DIR}/src/main/resources/sql"
SCHEMA_SQL="${SQL_DIR}/01-schema.sql"
SEED_SQL="${SQL_DIR}/02-seed-readwrite.sql"

command -v mysql >/dev/null || { printf '缺少 mysql 客户端（brew install mysql-client），或改用 README §三 的 pymysql 方式执行 SQL\n' >&2; exit 2; }
[[ -f "$SCHEMA_SQL" ]] || { printf '找不到建表脚本：%s\n' "$SCHEMA_SQL" >&2; exit 2; }

# 统一连接参数：--no-defaults 避免本机 my.cnf 干扰；密码走命令行，仅用于本地开发库
mysql_exec() {
  mysql --no-defaults -h"$MYSQL_HOST" -P"$MYSQL_PORT" -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" \
        --default-character-set=utf8mb4 "$@"
}

printf '目标实例 : %s:%s（用户 %s）\n' "$MYSQL_HOST" "$MYSQL_PORT" "$MYSQL_USER"
mysql_exec -e 'SELECT VERSION() AS version;' || { printf '连接失败，请确认 MySQL 已启动且账号可用\n' >&2; exit 1; }

if [[ "$MODE" == "check" ]]; then
  printf '\n检查各场景的库与表：\n'
  mysql_exec -N -e "
    SELECT table_schema, COUNT(*) AS tables_count
      FROM information_schema.tables
     WHERE table_schema IN ('sharding_ds_0','sharding_ds_1',
                            'sharding_custom_0','sharding_custom_1',
                            'sharding_rw_master','sharding_rw_slave_0','sharding_rw_slave_1',
                            'sharding_encrypt','sharding_shadow_prod','sharding_shadow_test')
     GROUP BY table_schema ORDER BY table_schema;"
  exit 0
fi

printf '\n>>> 执行建表脚本 %s\n' "$SCHEMA_SQL"
mysql_exec < "$SCHEMA_SQL"
printf '    完成\n'

if [[ "$MODE" == "all" || "$MODE" == "seed" ]]; then
  if [[ -f "$SEED_SQL" ]]; then
    printf '\n>>> 执行读写分离演示数据 %s\n' "$SEED_SQL"
    mysql_exec < "$SEED_SQL"
    printf '    完成\n'
  else
    printf '找不到 %s，跳过灌数据\n' "$SEED_SQL" >&2
  fi
fi

printf '\n各库表数量：\n'
mysql_exec -N -e "
  SELECT table_schema, COUNT(*) AS tables_count
    FROM information_schema.tables
   WHERE table_schema IN ('sharding_ds_0','sharding_ds_1',
                          'sharding_custom_0','sharding_custom_1',
                          'sharding_rw_master','sharding_rw_slave_0','sharding_rw_slave_1',
                          'sharding_encrypt','sharding_shadow_prod','sharding_shadow_test')
   GROUP BY table_schema ORDER BY table_schema;"

printf '\n预期结果：\n'
printf '  sharding_ds_0 / sharding_ds_1        各 9 张表（订单 2 + 明细 2 + 线路 1 + 链路日志 2 + 发票 2）\n'
printf '  sharding_custom_0 / sharding_custom_1 各 3 张表（202510 / 202511 / 202512）\n'
printf '  sharding_rw_master / slave_0 / slave_1 各 1 张表\n'
printf '  sharding_encrypt                      1 张表\n'
printf '  sharding_shadow_prod / sharding_shadow_test 各 1 张表\n'
printf '\n初始化完成，可以按场景启动应用（见模块 README 的「五、启动与验证」）\n'
