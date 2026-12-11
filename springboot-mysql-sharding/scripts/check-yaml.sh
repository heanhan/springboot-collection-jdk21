#!/usr/bin/env bash
# =====================================================================================
# YAML 语法自检：校验本模块 resources 下所有 .yml / .yaml 能否被正常解析
#
# 为什么需要它：ShardingSphere 的规则文件里写错缩进、漏冒号、把 YAML 注释写成 `//`，
#   表现都不是「启动即报语法错」，而是数据源/规则装载阶段抛
#   ScannerException 或「找不到数据源」，排查成本远高于报错本身。
#   `//` 尤其阴险——YAML 只认 `#`，`//xxx` 会被当成普通标量或键的一部分静默解析过去。
#
# 为什么不用 python -c "import yaml"：本机 python3 没装 pyyaml。
#   这里直接用项目运行时同版本的 snakeyaml（Boot 3.5.16 → snakeyaml 2.4），
#   解析行为与应用启动时一致，不会「脚本报过、应用仍失败」。
#
# 用法：
#   bash scripts/check-yaml.sh                     # 检查 src/main/resources 下全部 YAML
#   bash scripts/check-yaml.sh a.yaml b.yml        # 只检查指定文件
#   SNAKEYAML_JAR=/path/to/snakeyaml-2.4.jar bash scripts/check-yaml.sh
#
# 退出码：0 全部通过；1 存在语法错误；2 环境缺依赖
# =====================================================================================
set -uo pipefail

MODULE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RES_DIR="${MODULE_DIR}/src/main/resources"
SNAKEYAML_JAR="${SNAKEYAML_JAR:-${HOME}/soft/repository/maven_repository/org/yaml/snakeyaml/2.4/snakeyaml-2.4.jar}"

[[ -f "$SNAKEYAML_JAR" ]] || {
  printf '找不到 snakeyaml：%s\n可设 SNAKEYAML_JAR 指定，或先执行 mvn -o dependency:copy-dependencies\n' "$SNAKEYAML_JAR" >&2
  exit 2
}
command -v java >/dev/null || { printf '缺少 java（JDK 11+ 支持单文件源码执行）\n' >&2; exit 2; }

if (($#)); then
  FILES=("$@")
else
  # 系统自带 bash 3.2 没有 mapfile，用 find -print0 手工收集
  FILES=()
  while IFS= read -r -d '' item; do FILES+=("$item"); done \
    < <(find "$RES_DIR" -type f \( -name "*.yml" -o -name "*.yaml" \) -print0 | sort -z)
fi
((${#FILES[@]})) || { printf '没有找到 YAML 文件（目录：%s）\n' "$RES_DIR" >&2; exit 2; }

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT
cat > "${WORK_DIR}/CheckYaml.java" <<'JAVA'
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;

/** 只做语法解析，不构造业务对象。规则文件里的 !SHARDING 等自定义 tag 会先删掉，
 *  否则 snakeyaml 会报「could not determine a constructor for the tag」而掩盖真正的语法问题。 */
public final class CheckYaml {

    public static void main(String[] args) throws Exception {
        int failed = 0;
        for (String arg : args) {
            Path path = Path.of(arg);
            if (!Files.exists(path)) {
                System.out.printf("FAIL  %s%n      文件不存在%n", path);
                failed++;
                continue;
            }
            String raw = Files.readString(path);
            // 规则里的 `- !SHARDING` 是「给后面的映射打 tag」，删掉 tag 只留 `-` 才是等价结构；
            // 若替换成字符串会让缩进关系变形，反而报出假的语法错。
            String stripped = raw.replaceAll("(?m)^(\\s*)-\\s*![A-Za-z_][A-Za-z0-9_.]*\\s*$", "$1-");
            try {
                long docs = 0;
                try (Reader reader = new StringReader(stripped)) {
                    Yaml yaml = new Yaml(new LoaderOptions());
                    for (Object ignored : yaml.loadAll(reader)) {
                        docs++;
                    }
                }
                System.out.printf("OK    %s（%d 个文档）%n", path, docs);
            } catch (Exception ex) {
                System.out.printf("FAIL  %s%n      %s%n", path,
                        String.valueOf(ex.getMessage()).replaceAll("(?s)\\R", "\n      "));
                failed++;
            }
        }
        System.exit(failed == 0 ? 0 : 1);
    }
}
JAVA

printf 'snakeyaml : %s\n' "$SNAKEYAML_JAR"
printf '待检查    : %d 个文件\n\n' "${#FILES[@]}"
java --source 21 -cp "$SNAKEYAML_JAR" "${WORK_DIR}/CheckYaml.java" "${FILES[@]}"
STATUS=$?

# 额外的约定检查：YAML 里没有 // 注释（项目约定 + 静默解析陷阱）
BAD_COMMENT="$(grep -rnE '^[[:space:]]*//' "${FILES[@]}" || true)"
if [[ -n "$BAD_COMMENT" ]]; then
  printf '\n发现 YAML 不支持的 // 注释（应改为 #）：\n%s\n' "$BAD_COMMENT"
  STATUS=1
fi

printf '\n%s\n' "$([[ $STATUS -eq 0 ]] && echo 'YAML 语法检查通过' || echo 'YAML 检查未通过，请按上面的报错修正')"
exit "$STATUS"
