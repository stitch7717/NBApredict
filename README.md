# 基于 SpringBoot + FastAPI 的 NBA 分析预测系统

本科毕业设计（软件工程）项目：数据驱动的 NBA 比赛胜负与比分预测系统。系统采用前后端分离 + 算法服务独立部署架构，基于 ESPN / Basketball-Reference / ESPN 伤病 / Kaggle 赔率多源数据，以 16 维特征的 Ridge 回归模型预测两队得分、再由分差换算胜率，并提供预测分析报告、用户体系与社区功能。

## 技术架构

```
前端表现层   Vue3 + Vite + Element Plus + ECharts + Pinia
     │  /api/* → Java 8080     /data/*、/algorithm/* → Python 8000（Vite / Nginx 代理）
后端服务层   Spring Boot 3.4 + MyBatis-Plus + Quartz + OkHttp
     │  HTTP（超时 / 重试 / 熔断 / 降级）
算法计算层   Python 3.11 + FastAPI + scikit-learn（Ridge 回归）
     │  JDBC / SQLAlchemy
数据持久层   MySQL 8.0（nba_predict）
```

**核心指标（9 折走查式回测，10,832 场验证样本）**

| 模型 | 胜率准确率 | 总分 MAE | 分差 MAE | Brier |
|---|---|---|---|---|
| Ridge（α=1.0，生产模型） | 65.21% | 15.05 | 10.87 | 0.2189 |
| 猜主队基线 | 56.18% | — | — | — |
| 盘口热门基准 | 67.6% | — | — | — |
| L7 市场信息消融配置（收盘线，方法学上限对照） | 67.93% | 14.33 | — | — |

## 目录结构

```
Project/
├── nba-predict-frontend/     Vue3 前端（Vite，开发端口 3000）
├── nba-predict-backend/      Spring Boot 后端（端口 8080，context-path /api）
├── nba-predict-algorithm/    Python FastAPI 算法服务（端口 8000）
│   ├── app/                  api / services / db / models / core / constants
│   ├── scripts/              数据采集、训练、回测、导入脚本
│   └── data/                 模型文件与缓存数据
├── nba-predict-sql/          MySQL 初始化脚本与备份
├── scripts/                  压测与运维辅助脚本
├── docs/                     竞品分析、交互原型
├── CLAUDE.md                 开发指南与防复发红线
├── 项目计划书.md             最终项目规划（依据开题报告）
├── 代码架构.md               系统架构与模块设计
├── 改进方案.md               待实现功能详细设计与实施顺序
└── resolve.md                技术总结、问题与修复记录
```

## 环境要求

| 组件 | 版本 |
|---|---|
| JDK | 21+（本项目使用 JDK 23 构建，pom 已开启注解处理 `maven.compiler.proc=full`） |
| Maven | 3.8+ |
| Python | 3.11 |
| Node.js | 18+ |
| MySQL | 8.0 |
| Redis | 可选（缓存；未配置时功能降级） |

## 快速开始

**0. 准备环境变量**（禁止把口令写进代码仓库；完整说明见《代码架构》9.2 节）

| 组件 | 变量 |
|---|---|
| 算法层（`nba-predict-algorithm/.env`，复制 `.env.example`） | `DB_HOST`、`DB_PORT`、`DB_USER`、`DB_PASSWORD`、`DB_NAME`、`API_HOST`、`API_PORT` |
| 后端 | `DB_PASSWORD`、`JWT_SECRET`、`ADMIN_PASSWORD`、`USER_PASSWORD`（可选 `REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`、`REDIS_DB`、`UPLOAD_DIR`） |

**1. 初始化数据库**（动库前必须先备份；当前库共 28 张业务表）

```bash
# 备份
mysqldump -u root -p --single-transaction --routines --triggers nba_predict > nba-predict-sql/backup_$(date +%Y%m%d).sql

# 新库按顺序执行
mysql -u root -p < nba-predict-sql/init.sql                                    # 基础业务表（15 张）
mysql -u root -p nba_predict < nba-predict-sql/18_quartz_and_observability.sql  # 任务锁 + 远程调用日志表
mysql -u root -p nba_predict < nba-predict-sql/19_community_features.sql       # 社区 8 表 + sys_user.status（幂等）
# sys_user、injury_record、player_roster 等表未包含在 init.sql 中，可从备份脚本或现有 nba_predict 库导出补齐
# Quartz 的 QRTZ_* 表由后端启动时自动幂等创建，无需手工执行
```

**2. 启动算法服务**

```bash
cd nba-predict-algorithm
python -m venv venv && venv\Scripts\activate      # Git Bash: source venv/Scripts/activate
pip install -r requirements.txt
set ENV=prod && python main.py                    # http://localhost:8000 ，/docs 查看接口文档；Windows 热重载不可靠，建议 ENV=prod
curl http://localhost:8000/health
```

**3. 启动后端**

```bash
cd nba-predict-backend
mvnw.cmd clean package -DskipTests                # JDK 21+（本项目 JDK 23 构建，pom 已开启 maven.compiler.proc=full）
set DB_PASSWORD=*** && set JWT_SECRET=*** && java -jar target/nba-predict-backend-1.0.0.jar
# http://localhost:8080/api，context-path=/api
```

**4. 启动前端**

```bash
cd nba-predict-frontend
npm install
npm run dev                                        # http://localhost:3000；/api→8080，/data、/algorithm→8000
npm run build                                      # 生产构建 dist/（Nginx 部署见《代码架构》9.5）
```

**5. 演示数据与验收脚本**（需三端已启动）

```bash
cd nba-predict-algorithm
SEED_DEMO_PASSWORD=你的演示口令 venv/Scripts/python.exe scripts/seed_community_data.py   # 社区演示数据（幂等）
venv/Scripts/python.exe ../scripts/verify_community_features.py                          # 接口/功能验收 66 项
venv/Scripts/python.exe ../scripts/ui_smoke_test.py                                      # 前端 14 页冒烟 + 截图
```

启动顺序：MySQL → Python 算法服务 → Spring Boot → 前端。完整的环境变量、部署、数据管道与论文素材索引见《代码架构》第九～十二节。

## 功能现状

截至 2026-12-20，21 项规划功能均已补齐实现并通过验收脚本（`scripts/verify_community_features.py` 66 项检查全部 PASS）：

- **已实现**：赛程浏览、比赛详情、球队数据、球员数据、比赛预测、预测分析报告、预测记录、注册登录（JWT + 统一鉴权拦截器）、市场数据管理、赛果回填与校准（含前端弹窗）、用户预测、个人中心、论坛交流、积分排行榜、球员评分、球队球员维护、用户管理、论坛管理、评分管理、积分记录清理、系统设置；另含统计分析页与定时任务管理页。
- **数据层已完成刷新（2026-12-20）**：bbref 采集改为 Playwright 无头浏览器 + Clash 代理（`scripts/bbref_fetch.py` 通过 Cloudflare 质询），10 个赛季球员数据重抓（`player_data` 5,619 行，WS/BPM/VORP 真实值），`team_shooting_zones` 150 行入库，身高/体重/生日/年龄等由 ESPN 名单接口回填（`scripts/backfill_player_bio_espn.py`），`points_std/points_cv` 回填 2,194 行。剩余：线上特征口径统一（D-05，论文已披露差异）、持续 50 并发压测。
- 执行记录见《改进方案》第 0.14 节；前端页面冒烟脚本 `scripts/ui_smoke_test.py`（14 个页面 0 Console 错误），截图输出到 `桌面/论文/_work/screenshots_real/`。

## 数据源

| 数据 | 来源 |
|---|---|
| 比赛记录（10 赛季：2016-17 至 2025-26，12,852 场） | ESPN 赛事接口（`scripts/fetch_espn_games.py`） |
| 球员 / 球队赛季基础与高阶数据、名单（10 赛季，`player_data` 5,619 行） | Basketball-Reference（`scripts/fetch_bbref_seasons.py`，通过 Playwright 无头浏览器 + Clash 代理 `127.0.0.1:7897` 抓取，见 `scripts/bbref_fetch.py`） |
| 球队分距离投篮（2025-26，150 行） | Basketball-Reference 球队页（`scripts/fetch_team_shooting.py`，同上） |
| 身高 / 体重 / 生日 / 年龄 / 球衣 / 球龄 | ESPN 球队名单接口（`scripts/backfill_player_bio_espn.py`） |
| 伤病报告 | ESPN injuries API（`scripts/fetch_injury_report.py`） |
| 历史赔率（12,848 条） | Kaggle 公开数据集（`scripts/import_kaggle_odds.py`） |

> stats.nba.com 已被拦截，不再作为数据源。

## 文档导航

| 文档 | 说明 |
|---|---|
| `项目计划书.md` | 最终项目规划（以开题报告为基线，含目标、研究内容、技术路线、进度） |
| `代码架构.md` | **主文档**：21 项功能对照（页面/接口/表）、前后端与算法层设计、完整 API、数据库 28 表、**构建/运行/部署（第九节）**、数据管道与刷新、测试验收、**论文素材索引（第十二节）** |
| `改进方案.md` | 社区功能详细设计（表结构、接口、页面、业务规则）与执行结果 0.14 |
| `resolve.md` | 技术总结、问题与修复记录（历史口径；最新指标以论文证据表为准） |
| `docs/竞品分析.md` | 行业对标与竞品分析 |
| `docs/prototype/README.md` | 交互原型说明 |
| `CLAUDE.md` | 开发指南与防复发红线（字段命名、代理、TDZ/HMR、数据源规则等） |
| `scripts/verify_community_features.py` / `ui_smoke_test.py` | 功能验收（66 项）/ 前端页面冒烟与截图脚本 |

## 注意事项

1. 动库前必须 `mysqldump`；写库脚本需幂等可重跑。
2. 新数据源接入前先测队名匹配率（断言 30 队全匹配），抓取后做数量断言。
3. 赛季常量统一用 `app/constants.py` 的 `SEASONS` / `CURRENT_SEASON`，禁止硬编码赛季。
4. Windows 下 uvicorn 热重载与 Vite HMR 对新文件不可靠，改动后直接重启服务并用接口 / `npm run build` 验证。
