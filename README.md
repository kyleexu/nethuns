# Nethuns 🚀

[![Java](https://img.shields.io/badge/Java-8+-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-2.7.18-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Maven](https://img.shields.io/badge/Maven-3.6+-blue.svg)](https://maven.apache.org/)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg)](https://github.com/xukyle-area/nethuns/pulls)

> 量化回测工具

## 📋 项目概述
Nethuns 是一个基于 Java 的量化回测工具，主要用于按规则在历史 K 线上执行交易策略，并导出结果。当前可用能力是历史数据获取、指标计算、规则回测和图表导出。实盘下单尚未实现。

## 🚀 主要功能

- **多数据源支持**：支持 Binance API、Futu OpenAPI 和 CSV 文件数据源
- **技术指标分析**：内置价格、SMA、EMA、RSI、MACD、布林带、ATR、ADX、KDJ、CCI、OBV、ROC、唐奇安通道（Donchian）和交叉指标
- **登录与会话**：`POST /api/auth/login` 签发 Bearer token；除登录外，`/api/*` 均需 `Authorization: Bearer …` 或 SSE 查询参数 `access_token`。每账号最多 **3** 个并发会话，第 4 次登录会踢掉最早会话
- **交易策略**：支持自定义交易规则和策略
- **实时数据**：后端订阅 Binance / Futu WebSocket，再通过 `GET /api/stream` 推给前端；断线时回退 REST。Futu 实时配额有限，全部富途标的订阅报价，K 线只订阅当前打开的标的和周期
- **图表分析**：回测结束后导出可直接打开的静态 HTML 报告
- **回测系统**：策略只产生买卖意图，由回测执行器按“上一根收盘出信号、下一根开盘成交”模拟成交
- **仿真盘**：仿真执行器使用真实行情和本地账本模拟成交，不向交易所下单
- **执行源选择**：app 按配置选择 `backtest` / `paper` / `binance` / `futu`

## 📁 项目架构

项目采用多模块设计，各模块职责如下：

```
nethuns/
├── commons/          # 公共模型、枚举、异常和工具
├── market/           # 行情接入：Binance / Futu / CSV
├── engine/           # 指标、规则、Broker 接口、回测运行
├── execution/        # 回测 / 仿真 / Binance / Futu 执行器
├── persistence/      # 数据库查询和表一一映射对象
└── app/              # 启动入口、执行源配置和示例策略
```

依赖方向：`app → execution → engine → commons`，`app → engine → commons`，`app → market → commons`，`app → persistence`。`engine` 不依赖 `market`、`execution` 或 `persistence`。

### 模块详细说明

#### 🔧 Commons 模块
- 常量定义（交易对、时间周期等）
- 通用工具类（JSON、日期、集合操作等）
- 数据模型（K线等）
- 枚举（任务模式、状态、Broker 种类、执行源等）
- 异常类

#### 📊 Market 模块
- Binance API 集成（REST 和 WebSocket）
- Futu OpenAPI 历史 K 线和行情快照
- CSV 数据读取
- Retrofit HTTP 客户端配置
- 数据转换和处理

#### ⚙️ Engine 模块
- 技术指标计算与封装（价格、SMA、EMA、RSI、MACD、布林带、ATR、ADX、KDJ、CCI、OBV、ROC、Donchian、交叉指标）
- 交易规则引擎（上穿、下穿、大于、小于、上升、下降，以及与或非组合）
- Broker 接口与 LedgerBroker：策略与成交解耦，回测和模拟盘共用本地账本
- HTML 回测报告导出
- TradeEventProxy：接收全部事件。处理 `New`，任务已创建则拦截，正常情况下分发给该任务的执行器
- TradeRuntime：回测和模拟盘共用执行器，消费代理分发来的 warmup、交易 bar 和停止

#### 💹 Execution 模块
- BinanceBroker / FutuBroker：实盘执行占位，下单尚未实现
- BrokerFactory：按执行源创建具体 Broker

#### 🗄️ Persistence 模块
- 表结构 `schema.sql` 和旧表迁移
- 每张表对应一个映射对象
- 表查询和写入

#### 🎯 App 模块
- Spring Boot 应用程序入口
- 读取 `NETHUNS_EXECUTION`，由 `GET /api/execution` 报告当前执行源
- 业务对象和表映射对象的转换在 `com.gantenx.nethuns.model.converter`
- 具体交易策略实现
- REST API 控制器
- 应用配置和日志

## 🛠️ 技术栈

- **框架**：Spring Boot 2.7.18
- **构建工具**：Maven
- **Java 版本**：Java 8
- **HTTP 客户端**：Retrofit2 + OkHttp3
- **WebSocket**：Java-WebSocket
- **报告展示**：静态 HTML + Canvas
- **JSON 处理**：Gson
- **日志**：Logback + SLF4J
- **工具库**：Lombok, Apache Commons

## 🚀 快速开始

### 环境要求

- Java 8 或更高版本
- Maven 3.6+
- Binance API 密钥（仅签名接口需要；加密货币公共行情可不配置）
- Futu AppKey 和 Ed25519 私钥（美股 ETF 回测需要）

### 安装步骤

1. **克隆项目**
   ```bash
   git clone https://github.com/xukyle-area/nethuns.git
   cd nethuns
   ```

2. **编译项目**
   ```bash
   mvn clean install
   ```

3. **配置 API 密钥**（仅签名接口需要）

   **方法 1：使用环境变量（推荐）**
   ```bash
   export BINANCE_API_KEY=your_api_key_here
   export BINANCE_API_SECRET=your_api_secret_here
   export FUTU_APP_KEY=your_futu_app_key_here
   export FUTU_PRIVATE_KEY_FILE=/absolute/path/to/futu-private.pem
   ```
   
   **方法 2：使用 .env 文件**
   ```bash
   # 复制示例文件
   cp .env.example .env
   
   # 编辑 .env 文件，填入真实的 API 密钥
   # BINANCE_API_KEY=your_api_key_here
   # BINANCE_API_SECRET=your_api_secret_here
   # FUTU_APP_KEY=your_futu_app_key_here
   # FUTU_PRIVATE_KEY_FILE=/absolute/path/to/futu-private.pem
   ```
   
   **方法 3：使用启动脚本**
   ```bash
   # 使用提供的启动脚本，会自动加载 .env 文件
   ./start.sh
   ```
   
   ⚠️ **重要安全提醒**：
   - 项目已移除所有硬编码的 API 密钥
   - `.env` 文件已被 `.gitignore` 忽略，不会提交到版本控制
   - 请勿在任何配置文件中直接写入真实的 API 密钥
   - 生产环境建议使用专门的密钥管理服务

4. **运行应用**
   
   **方法 1：使用启动脚本（推荐）**
   ```bash
   ./start.sh
   ```
   
   **方法 2：直接使用 Maven**
   ```bash
   cd app
   mvn spring-boot:run
   ```
   
   **方法 3：使用环境变量启动**
   ```bash
   export BINANCE_API_KEY=your_key
   export BINANCE_API_SECRET=your_secret
   cd app
   mvn spring-boot:run
   ```

## 📈 使用示例

### RSI 策略回测

```java
public class RsiStrategy {
    public static void main(String[] args) {
        Symbol symbol = Symbol.QQQUSD;
        String startStr = "20240101";
        String endStr = "20241001";
        long start = DateUtils.getTimestamp(startStr);
        long end = DateUtils.getTimestamp(endStr);

        Map<Long, Candle> klineMap = new DefaultMarketData().getKLineMap(symbol, Period.D_1, start, end);

        RsiIndicator rsiIndicator = new RsiIndicator(klineMap);
        CrossedDownIndicatorRule buyRule = new CrossedDownIndicatorRule(rsiIndicator, 30.0d);
        CrossedUpIndicatorRule sellRule = new CrossedUpIndicatorRule(rsiIndicator, 70.0d);

        ExecutorConfig config = ExecutorConfig.defaultConfig()
                .setVerboseLogging(true);
        RuleBasedTradingStrategy strategy =
                new RuleBasedTradingStrategy("RSI Strategy", buyRule, sellRule, config);

        TradeEventProxy proxy = new TradeEventProxy();
        proxy.onEvent(TradeEvent.create(new TradeNew("demo", TradeMode.BACKTEST, symbol, Period.D_1,
                new TradingConfig(), strategy, config, BrokerKind.MOCK)));
        List<Long> timestamps = new ArrayList<Long>(klineMap.keySet());
        timestamps.sort(Long::compareTo);
        for (Long timestamp : timestamps) {
            proxy.onEvent(TradeEvent.bar("demo", klineMap.get(timestamp)));
        }
        proxy.onEvent(TradeEvent.stop("demo"));
    }
}
```

回测约定：

- 指标使用当日收盘价计算
- 买卖信号在下一根 K 线开盘价成交
- 手续费计入账户余额和单笔盈亏

### RSI 仿真盘

通过 `POST /api/papers` 启动仿真盘。服务拉取该标的已收盘 K 线预热本地账本，再在 K 线收盘事件到达时推进新的已收盘 bar；事件缺失时按 `pollSeconds` 回退读取行情。规则仍是上一根收盘出信号、当前开盘成交。仿真盘不会向 Futu 或 Binance 下单。`binance` 和 `futu` 目前只会选中对应执行器，真正下单仍会失败。

### 实时数据获取

```java
public class SocketMain {
    public static void main(String[] args) {
        String binanceUrl = "wss://stream.binance.com:9443/stream";
        SocketTask.startSocketJob(binanceUrl, Callback::klineCallback, 
                                Collections.singleton(Symbol.BTCUSDT),
                                Subscriber::subscribeKline);
    }
}
```

## 📊 支持的交易对

- **加密货币**：BTC、ETH、DOGE、PEPE、SOL、BNB、XRP、ADA、AVAX、LINK、DOT、LTC、UNI、ATOM、NEAR，计价 USDT
- **美股**：QQQ、TQQQ、SQQQ、SPY、AAPL、MSFT、NVDA、TSLA、AMZN、GOOGL、META（通过 Futu `US.*` 拉取）
- **港股**：00700 腾讯、09988 阿里巴巴、03690 美团、01810 小米、00005 汇丰、00941 中国移动、01299 友邦、02318 中国平安、02800 盈富基金（通过 Futu `HK.*` 拉取，计价 HKD）

## 🔧 配置说明

### 日志配置

项目使用 Logback 进行日志管理，日志文件存储在 `alpha/logs/` 目录下：
- `application.log`：当前日志
- `application-yyyy-MM-dd.log`：按日期分割的历史日志

### API 配置

Binance REST 地址位于 `Constants.java`：
```java
public static final String BINANCE_URL = "https://api.binance.com";
```

签名接口读取环境变量 `BINANCE_API_KEY` 和 `BINANCE_API_SECRET`。公共 K 线接口不需要密钥。

美股历史 K 线走 Futu HTTP OpenAPI：

```bash
FUTU_APP_KEY=your_futu_app_key_here
FUTU_PRIVATE_KEY_FILE=/absolute/path/to/futu-private.pem
FUTU_HOST=https://webapi.futunn.com
FUTU_AUTYPE=0
```

`FUTU_AUTYPE`：`0` 不复权，`1` 前复权，`2` 后复权。默认 `0`，与原先 CSV 未复权价格对齐。

执行源：

```bash
NETHUNS_EXECUTION=paper
```

可选值：`backtest`、`paper`、`binance`、`futu`。未配置时 `GET /api/execution` 默认报告 `paper`。回测和仿真盘实际下单走本地 `LedgerBroker`。`binance` / `futu` 实盘下单尚未实现。

### 性能参数

关键性能参数配置：
- **RSI 周期**：6（可在 `Constants.java` 中调整）
- **初始资金**：10,000 USDT
- **交易手续费**：0.1%
- **最大数据天数**：1500天（Binance API 限制）

## 📁 数据存储

- **导出数据**：`alpha/export/` 目录下按日期和时间组织 HTML 回测报告，并同时写出同名 JSON。直接用浏览器打开 HTML 可查看 K 线与成交
- **数据库**：保存报告索引与载荷、回测任务、已保存策略、仿真盘账本和标的目录，启动时自动建表。标的表 `symbol` 的 `periods` 以 JSON 数组保存该标的支持的 K 线周期，例如 `["1m","15m","30m","1h","4h","1d"]`
  - PostgreSQL：设置环境变量 `NETHUNS_DB_URL=jdbc:postgresql://127.0.0.1:5432/nethuns`、`NETHUNS_DB_USER`、`NETHUNS_DB_PASSWORD`
  - SQLite：未设置 `NETHUNS_DB_URL` 时使用 `alpha/nethuns.db`，可用 `NETHUNS_DB_PATH` 覆盖
  - 从 SQLite 迁移：停掉后端后执行 `python3 scripts/sqlite_to_postgres.py alpha/nethuns.db | psql -v ON_ERROR_STOP=1 -d nethuns`，脚本会建表并导入数据，目标表必须为空
- **报告 API**：`GET /api/reports` 列出已导出报告（含 `strategy`、`strategyId`、`period`，可用 `?strategy=` 按策略 id 或名称筛选），`DELETE /api/reports/{id}` 删除报告，`GET /api/reports/{id}` 返回报告 JSON（含摘要、K 线、资金曲线、订单和成交）。前端仓库 [nethuns-front](https://github.com/kyleexu/nethuns-front) 通过这些接口浏览报告
- **策略 API**：`GET/POST /api/strategies`，`GET/PUT/DELETE /api/strategies/{id}`。策略保存名称、指标和买卖规则，不含交易对和时间
- **回测 API**：`POST /api/backtests` 可提交 `strategyId` 以及交易对、周期、起止日期；也可继续提交 RSI 或内联 `indicators` / `entry` / `exit`。`GET /api/backtests/{id}` 查询任务状态
- **登录 API**：`POST /api/auth/login`（JSON：`username`、`password`）返回 `token`、`expiresAt`；若踢掉旧会话则 `displacedOtherSessions: true`。`GET /api/auth/session` 校验当前 token，`POST /api/auth/logout` 作废 token。环境变量：`NETHUNS_AUTH_USER`、`NETHUNS_AUTH_PASSWORD`、`NETHUNS_AUTH_TOKEN_HOURS`（默认 24）。未配置用户名密码时登录接口返回 503
- **行情 API**：`GET /api/quote?symbol=`、`GET /api/klines?symbol=&period=&start=&end=`、`GET /api/stream?symbol=&period=`（SSE 实时推送，可带 `access_token`）。请求的标的和周期必须在标的表中
- **标的 API**：`GET /api/symbols` 仅返回 **启用** 的标的；`GET /api/symbols?all=true` 含停用项（管理页用）。字段含 `periods`、`enabled`（手动开关，等价软删除）。`POST` / `PUT` / `DELETE` 同路径；写操作会刷新内存目录，并在订阅集合变化时重载行情 WebSocket
- **Binance 行情入口**：使用原来的 `https://api.binance.com` 和 `wss://stream.binance.com:9443/stream`。若设置了 `HTTPS_PROXY` / `HTTP_PROXY`，REST 和 WebSocket 会走该代理。主站不可达时仍可回退到 `data-api.binance.vision` / `data-stream.binance.vision`。可用 `BINANCE_MARKET_URL`、`BINANCE_STREAM_URL` 覆盖
- **仿真盘 API**（`/api/papers`）：`GET` 列表；`POST` 按 `symbol`、`strategyId`、可选 `pollSeconds` 启动；`GET /{id}` 详情；`GET /{id}/chart` 图表数据；`POST /{id}/stop` 停止；`DELETE /{id}` 删除。仿真盘不下真单
- **执行源 API**：`GET /api/execution` 报告当前执行源；Binance / Futu 实盘下单仍未实现
- **CSV 数据**：`data/` 目录存放历史数据文件
- **日志文件**：`alpha/logs/` 目录

## 测试

运行全部单元测试：

```bash
mvn test
```

测试默认使用 SQLite。设置 `NETHUNS_TEST_DB_URL`、`NETHUNS_TEST_DB_USER`、`NETHUNS_TEST_DB_PASSWORD` 后改用指定的 PostgreSQL 测试库。

当前测试覆盖手续费计算、买卖记账、回测成交时点、规则组合、RSI、均线、MACD、布林带、ATR、交易日 CSV 读取、Futu 签名、K 线字段映射、行情快照解析、执行源选择、仿真盘与回测信号一致性、持续仿真盘推进，以及 HTML 报告渲染。Binance / Futu 实盘下单仍未纳入自动化测试。

## 🔧 故障排除

### 常见问题

**Q: API 调用失败怎么办？**
A: 检查 API 密钥配置是否正确，确保网络连接正常，查看日志文件获取详细错误信息。

**Q: 回测数据不准确？**
A: 确认数据源的时间范围不超过1500天，检查 K线数据的完整性。

**Q: 内存使用过高？**
A: 对于大量历史数据，考虑分批处理或增加 JVM 堆内存大小：`-Xmx2g`

**Q: 图表生成失败？**
A: 确保系统支持图形界面，或在无头模式下运行：`-Djava.awt.headless=true`

## �🤝 贡献指南

1. Fork 项目
2. 创建功能分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 创建 Pull Request

## 🗺️ 发展路线图

### 已完成
- ✅ 基础回测架构
- ✅ Binance 行情 API 集成
- ✅ RSI 策略实现
- ✅ 图表生成和数据导出
- ✅ WebSocket 行情订阅
- ✅ 核心回测单元测试
- ✅ 仿真盘本地账本与回测信号核对
- ✅ 独立 execution 模块，并由 app 配置选择执行源
- ✅ 价格、均线、RSI、MACD、布林带、ATR 与比较规则

### 进行中
- 🔄 回测报告中的风险指标

### 计划中
- ✅ PostgreSQL / SQLite 持久化报告、回测任务、已保存策略、仿真盘账本和标的目录
- 📋 实盘下单与对账
- 📋 多交易所支持
- 📋 实时告警系统

## ⚠️ 免责声明

本项目仅供学习和研究使用。使用本系统进行实盘交易需要您自行承担风险。加密货币交易具有高风险性，可能导致资金损失。在使用本系统前，请确保您完全理解相关风险。

## 📄 许可证

本项目采用 MIT 许可证 - 详见 [LICENSE](LICENSE) 文件

## 📞 联系方式

- 项目仓库：[https://github.com/xukyle-area/nethuns](https://github.com/xukyle-area/nethuns)
- 问题反馈：请通过 GitHub Issues 提交

---

⭐ 如果这个项目对您有帮助，请给它一个星标！