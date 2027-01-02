package com.gantenx.nethuns;

import com.gantenx.nethuns.auth.AuthService;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.symbol.service.SymbolCatalog;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ApiIntegrationTest {

    private static final Symbol QQQ = new Symbol("QQQ", "QQQ", "USD", "FUTU");
    static final String TEST_TOKEN = "test-access-token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private SymbolCatalog symbols;

    @Autowired
    private AuthService auth;

    @MockBean
    private MarketData marketData;

    @BeforeEach
    void seedListedSymbol() {
        auth.prepare();
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM symbol WHERE symbol = ?", Integer.class, "QQQ");
        if (count == null || count.intValue() == 0) {
            jdbc.update(
                    "INSERT INTO symbol (symbol, base, quote, source, periods, sort_order) VALUES (?,?,?,?,?,?)",
                    "QQQ", "QQQ", "USD", "FUTU", "[\"1m\",\"15m\",\"30m\",\"1h\",\"4h\",\"1d\"]", 0);
        }
        symbols.loadFromDatabase();
        jdbc.update("DELETE FROM auth_token WHERE token = ?", TEST_TOKEN);
        long now = System.currentTimeMillis();
        Long accountId = jdbc.queryForObject("SELECT id FROM account WHERE username = ?", Long.class, "nethuns-test");
        jdbc.update("INSERT INTO auth_token (token, expires_at, created_at, account_id) VALUES (?, ?, ?, ?)", TEST_TOKEN,
                Long.valueOf(now + 24L * 60L * 60L * 1000L), Long.valueOf(now), accountId);
    }

    @org.junit.jupiter.api.AfterEach
    void removeTestToken() {
        jdbc.update("DELETE FROM auth_token WHERE token = ?", TEST_TOKEN);
    }

    @AfterAll
    void removeTestAccount() {
        jdbc.update("DELETE FROM auth_token WHERE token = ?", TEST_TOKEN);
        jdbc.update("DELETE FROM auth_token WHERE account_id IN (SELECT id FROM account WHERE username = ?)",
                "nethuns-test");
        jdbc.update("DELETE FROM account WHERE username = ?", "nethuns-test");
    }

    @TestConfiguration
    static class AuthHeaderConfig {
        @Bean
        MockMvcBuilderCustomizer authHeader() {
            return builder -> builder.defaultRequest(get("/").header("Authorization", "Bearer " + TEST_TOKEN));
        }
    }

    @Test
    void listsSymbolsAndKlines() throws Exception {
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());

        mockMvc.perform(get("/api/symbols")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[0].periods", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[0].periods[0]").value("1m"));
        mockMvc.perform(get("/api/klines").param("symbol", "QQQ").param("period", "2h").param("start", "20240101")
                .param("end", "20240110")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/klines").param("symbol", "QQQ").param("start", "20240101").param("end", "20240110"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.candles", hasSize(greaterThan(0))));
        when(marketData.getQuote(QQQ)).thenReturn(
                new QuoteSnapshot("QQQ", "FUTU", DecimalUtils.of("101.5"), DecimalUtils.of(100),
                        DecimalUtils.of(102), DecimalUtils.of("99.5"), DecimalUtils.of("100.5"), 1L, false));
        mockMvc.perform(get("/api/quote").param("symbol", "QQQ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("QQQ")).andExpect(jsonPath("$.last").value(101.5))
                .andExpect(jsonPath("$.source").value("FUTU")).andExpect(jsonPath("$.stale").value(false));
    }

    @Test
    void allowsStrategyEditAndDeleteFromConfiguredOrigin() throws Exception {
        mockMvc.perform(put("/api/strategies/missing").header("Origin", "http://localhost:5173")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/strategies/missing").header("Origin", "http://localhost:5173"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/strategies/missing").header("Origin", "http://evil.example"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reportsLiveOrdersAreNotImplemented() throws Exception {
        mockMvc.perform(get("/api/execution")).andExpect(status().isOk())
                .andExpect(jsonPath("$.liveOrdersImplemented").value(false));
    }

    @Test
    void runsBacktestJobAgainstMockedKlines() throws Exception {
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());

        String strategyId = createRsiStrategy("RSI");
        MvcResult submitted = mockMvc
                .perform(post("/api/backtests").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"strategyId\":\"" + strategyId
                                + "\",\"symbol\":\"QQQ\",\"startDate\":\"20240101\",\"endDate\":\"20240120\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String body = submitted.getResponse().getContentAsString();
        String id = body.replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        String status = "RUNNING";
        for (int i = 0; i < 40 && !"SUCCEEDED".equals(status) && !"FAILED".equals(status); i++) {
            Thread.sleep(100);
            MvcResult detail = mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk()).andReturn();
            String detailBody = detail.getResponse().getContentAsString();
            if (detailBody.contains("\"status\":\"SUCCEEDED\"")) {
                status = "SUCCEEDED";
            } else if (detailBody.contains("\"status\":\"FAILED\"")) {
                status = "FAILED";
                throw new AssertionError(detailBody);
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals("SUCCEEDED", status);
        mockMvc.perform(get("/api/backtests")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThan(0))));

        mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("SUCCEEDED"));
        mockMvc.perform(get("/api/backtests").param("strategy", "RSI")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].period").value("1d"));
        mockMvc.perform(get("/api/backtests").param("strategy", "no-such-strategy")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("1d"))
                .andExpect(jsonPath("$.strategy").value("RSI"))
                .andExpect(jsonPath("$.params.strategyId").value(strategyId))
                .andExpect(jsonPath("$.params.initialBalance").value(10000.0))
                .andExpect(jsonPath("$.params.feeMode").value("RATE"))
                .andExpect(jsonPath("$.indicators", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.equity", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.buyHoldEquity", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.summary.winRate").isNumber())
                .andExpect(jsonPath("$.summary.maxDrawdownPct").isNumber())
                .andExpect(jsonPath("$.summary.buyHoldReturnPct").isNumber());
        mockMvc.perform(get("/api/backtests").param("strategy", "RSI"))
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].buyHoldReturnPct").isNotEmpty());
        mockMvc.perform(delete("/api/backtests/" + id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/strategies/" + strategyId)).andExpect(status().isOk());
    }

    @Test
    void runsRuleBacktestAgainstMockedKlines() throws Exception {
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());

        String strategyPayload = "{"
                + "\"name\":\"RULES\","
                + "\"indicators\":["
                + "{\"id\":\"fast\",\"type\":\"SMA\",\"period\":2,\"source\":\"close\"},"
                + "{\"id\":\"slow\",\"type\":\"SMA\",\"period\":3,\"source\":\"close\"}"
                + "],"
                + "\"entry\":{\"type\":\"crossUp\",\"left\":\"fast\",\"right\":\"slow\"},"
                + "\"exit\":{\"type\":\"crossDown\",\"left\":\"fast\",\"right\":\"slow\"}"
                + "}";
        MvcResult created = mockMvc.perform(post("/api/strategies").contentType(MediaType.APPLICATION_JSON)
                .content(strategyPayload)).andExpect(status().isOk()).andReturn();
        String strategyId = firstJsonId(created.getResponse().getContentAsString());
        String payload = "{\"strategyId\":\"" + strategyId
                + "\",\"symbol\":\"QQQ\",\"startDate\":\"20240101\",\"endDate\":\"20240120\"}";
        MvcResult submitted = mockMvc.perform(post("/api/backtests").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.strategy").value("RULES"))
                .andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String id = submitted.getResponse().getContentAsString().replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        String status = "RUNNING";
        for (int i = 0; i < 40 && !"SUCCEEDED".equals(status) && !"FAILED".equals(status); i++) {
            Thread.sleep(100);
            MvcResult detail = mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk()).andReturn();
            String detailBody = detail.getResponse().getContentAsString();
            if (detailBody.contains("\"status\":\"SUCCEEDED\"")) {
                status = "SUCCEEDED";
            } else if (detailBody.contains("\"status\":\"FAILED\"")) {
                throw new AssertionError(detailBody);
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals("SUCCEEDED", status);
        mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.strategy").value("RULES"))
                .andExpect(jsonPath("$.indicators", hasSize(greaterThan(1))));
        mockMvc.perform(delete("/api/backtests/" + id)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/strategies/" + strategyId)).andExpect(status().isOk());
    }

    @Test
    void savesStrategyAndRunsBacktestFromStrategyId() throws Exception {
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());

        String payload = "{"
                + "\"name\":\"SMA cross\","
                + "\"indicators\":["
                + "{\"id\":\"fast\",\"type\":\"SMA\",\"period\":2,\"source\":\"close\"},"
                + "{\"id\":\"slow\",\"type\":\"SMA\",\"period\":3,\"source\":\"close\"}"
                + "],"
                + "\"entry\":{\"type\":\"crossUp\",\"left\":\"fast\",\"right\":\"slow\"},"
                + "\"exit\":{\"type\":\"crossDown\",\"left\":\"fast\",\"right\":\"slow\"}"
                + "}";
        MvcResult created = mockMvc.perform(post("/api/strategies").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.name").value("SMA cross")).andReturn();
        String strategyId = firstJsonId(created.getResponse().getContentAsString());

        mockMvc.perform(get("/api/strategies")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThan(0))));
        mockMvc.perform(get("/api/strategies/" + strategyId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.entry.type").value("crossUp"))
                .andExpect(jsonPath("$.buyPct").value(100.0))
                .andExpect(jsonPath("$.addPct").value(100.0))
                .andExpect(jsonPath("$.sellPct").value(100.0))
                .andExpect(jsonPath("$.maxPositionPct").value(100.0));
        mockMvc.perform(put("/api/strategies/" + strategyId).contentType(MediaType.APPLICATION_JSON)
                .content(payload.replace("SMA cross", "SMA cross v2"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("SMA cross v2"));

        MvcResult submitted = mockMvc
                .perform(post("/api/backtests").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"strategyId\":\"" + strategyId + "\",\"symbol\":\"QQQ\",\"startDate\":\"20240101\",\"endDate\":\"20240120\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.strategy").value("SMA cross v2"))
                .andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String id = submitted.getResponse().getContentAsString().replaceAll(".*\"id\":\"([^\"]+)\".*", "$1");

        String status = "RUNNING";
        for (int i = 0; i < 40 && !"SUCCEEDED".equals(status) && !"FAILED".equals(status); i++) {
            Thread.sleep(100);
            MvcResult detail = mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk()).andReturn();
            String detailBody = detail.getResponse().getContentAsString();
            if (detailBody.contains("\"status\":\"SUCCEEDED\"")) {
                status = "SUCCEEDED";
            } else if (detailBody.contains("\"status\":\"FAILED\"")) {
                throw new AssertionError(detailBody);
            }
        }
        org.junit.jupiter.api.Assertions.assertEquals("SUCCEEDED", status);
        mockMvc.perform(get("/api/backtests/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.strategy").value("SMA cross v2"))
                .andExpect(jsonPath("$.params.strategyId").value(strategyId));

        mockMvc.perform(delete("/api/backtests/" + id)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/strategies/" + strategyId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(strategyId));
        mockMvc.perform(get("/api/strategies/" + strategyId)).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/backtests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"strategyId\":\"" + strategyId + "\",\"symbol\":\"QQQ\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void paperSessionStartsAndStops() throws Exception {
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());
        when(marketData.getLastPrice(any(Symbol.class))).thenReturn(DecimalUtils.of(100));

        mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"QQQ\",\"pollSeconds\":60}")).andExpect(status().isBadRequest());

        String payload = "{"
                + "\"name\":\"Paper SMA\","
                + "\"indicators\":["
                + "{\"id\":\"fast\",\"type\":\"SMA\",\"period\":2,\"source\":\"close\"},"
                + "{\"id\":\"slow\",\"type\":\"SMA\",\"period\":3,\"source\":\"close\"}"
                + "],"
                + "\"entry\":{\"type\":\"crossUp\",\"left\":\"fast\",\"right\":\"slow\"},"
                + "\"exit\":{\"type\":\"crossDown\",\"left\":\"fast\",\"right\":\"slow\"},"
                + "\"buyPct\":50,\"sellPct\":100"
                + "}";
        MvcResult created = mockMvc.perform(post("/api/strategies").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andReturn();
        String strategyId = firstJsonId(created.getResponse().getContentAsString());

        MvcResult started = mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"QQQ\",\"strategyId\":\"" + strategyId + "\",\"pollSeconds\":60}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.strategyId").value(strategyId))
                .andExpect(jsonPath("$.strategyName").value("Paper SMA"))
                .andExpect(jsonPath("$.initialBalance").value(10000.0))
                .andExpect(jsonPath("$.period").value("1d"))
                .andExpect(jsonPath("$.feeMode").value("RATE"))
                .andExpect(jsonPath("$.balance").value(10000.0))
                .andExpect(jsonPath("$.orders", hasSize(0))).andReturn();
        String sessionId = firstJsonId(started.getResponse().getContentAsString());
        MvcResult startedAgain = mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"symbol\":\"QQQ\",\"strategyId\":\"" + strategyId + "\",\"pollSeconds\":60}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("RUNNING")).andReturn();
        String secondId = firstJsonId(startedAgain.getResponse().getContentAsString());
        mockMvc.perform(get("/api/papers")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
        mockMvc.perform(get("/api/papers/" + sessionId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"))
                .andExpect(jsonPath("$.strategyId").value(strategyId))
                .andExpect(jsonPath("$.strategyName").value("Paper SMA"));
        mockMvc.perform(post("/api/papers/" + sessionId + "/stop")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("STOPPED"))
                .andExpect(jsonPath("$.strategyName").value("Paper SMA"));
        mockMvc.perform(get("/api/papers/" + secondId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RUNNING"));
        mockMvc.perform(post("/api/papers/" + secondId + "/stop")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/papers/" + sessionId)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/papers/" + secondId)).andExpect(status().isOk());
        MvcResult fee = mockMvc.perform(post("/api/fee-templates").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"美股按笔\",\"market\":\"US\",\"feeMode\":\"FIXED\",\"feeValue\":2}"))
                .andExpect(status().isOk()).andReturn();
        String feeTemplateId = firstJsonId(fee.getResponse().getContentAsString());
        MvcResult custom = mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON).content(
                "{\"symbol\":\"QQQ\",\"strategyId\":\"" + strategyId
                        + "\",\"pollSeconds\":60,\"initialBalance\":25000,\"feeTemplateId\":\"" + feeTemplateId + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.initialBalance").value(25000.0))
                .andExpect(jsonPath("$.feeTemplateId").value(feeTemplateId))
                .andExpect(jsonPath("$.feeMode").value("FIXED")).andExpect(jsonPath("$.feeValue").value(2.0)).andReturn();
        String customId = firstJsonId(custom.getResponse().getContentAsString());
        mockMvc.perform(post("/api/papers/" + customId + "/stop")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/papers/" + customId)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/fee-templates/" + feeTemplateId)).andExpect(status().isOk());
        MvcResult hourly = mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON).content(
                "{\"symbol\":\"QQQ\",\"strategyId\":\"" + strategyId + "\",\"period\":\"1h\",\"pollSeconds\":60}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.period").value("1h")).andReturn();
        String hourlyId = firstJsonId(hourly.getResponse().getContentAsString());
        mockMvc.perform(get("/api/papers/" + hourlyId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.period").value("1h"));
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(liveKlines());
        mockMvc.perform(get("/api/papers/" + hourlyId + "/chart")).andExpect(status().isOk())
                .andExpect(jsonPath("$.candles", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.indicators", hasSize(greaterThan(0))));
        mockMvc.perform(post("/api/papers/" + hourlyId + "/stop")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/papers/" + hourlyId)).andExpect(status().isOk());
        mockMvc.perform(post("/api/papers").contentType(MediaType.APPLICATION_JSON).content(
                "{\"symbol\":\"QQQ\",\"strategyId\":\"" + strategyId + "\",\"period\":\"2h\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/strategies/" + strategyId)).andExpect(status().isOk());
    }

    @Test
    void listsBuiltinIndicatorsAndRejectsDeletingThem() throws Exception {
        mockMvc.perform(get("/api/indicators")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='syssma20')].name").value("SMA(20)"))
                .andExpect(jsonPath("$[?(@.id=='sysrsi14')].builtin").value(true))
                .andExpect(jsonPath("$[?(@.id=='sysmacdsignal')].name").value("MACD(12,26,9) 信号线"))
                .andExpect(jsonPath("$[?(@.id=='sysmacdhist')].line").value("hist"))
                .andExpect(jsonPath("$[?(@.id=='sysbollupper')].name").value("BOLL(20,2) 上轨"))
                .andExpect(jsonPath("$[?(@.id=='sysdonchhigh20')].line").value("high"))
                .andExpect(jsonPath("$[?(@.id=='sysdonchlow20')].name").value("区间最低(20)"))
                .andExpect(jsonPath("$[?(@.id=='syskdjk')].line").value("k"))
                .andExpect(jsonPath("$[?(@.id=='syskdjd')].name").value("KDJ(9,3,3) D"))
                .andExpect(jsonPath("$[?(@.id=='syskdjj')].line").value("j"))
                .andExpect(jsonPath("$[?(@.id=='sysroc12')].name").value("变动率(12)"))
                .andExpect(jsonPath("$[?(@.id=='syscci20')].type").value("CCI"))
                .andExpect(jsonPath("$[?(@.id=='sysobv')].type").value("OBV"))
                .andExpect(jsonPath("$[?(@.id=='sysadx14')].line").value("adx"))
                .andExpect(jsonPath("$[?(@.id=='sysadxplus14')].name").value("+DI(14)"))
                .andExpect(jsonPath("$[?(@.id=='sysadxminus14')].line").value("minus"));
        mockMvc.perform(delete("/api/indicators/syssma20")).andExpect(status().isBadRequest());
        MvcResult created = mockMvc.perform(post("/api/indicators").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"RSI 6\",\"kind\":\"RAW\",\"type\":\"RSI\",\"period\":6}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isString()).andReturn();
        String indicatorId = firstJsonId(created.getResponse().getContentAsString());
        String strategyPayload = "{"
                + "\"name\":\"Uses RSI 6\","
                + "\"indicators\":[{\"id\":\"nrsi6\",\"type\":\"RSI\",\"period\":6,\"libraryId\":\"" + indicatorId + "\"}],"
                + "\"entry\":{\"type\":\"lt\",\"left\":\"nrsi6\",\"right\":30},"
                + "\"exit\":{\"type\":\"gt\",\"left\":\"nrsi6\",\"right\":70}"
                + "}";
        MvcResult strategy = mockMvc.perform(post("/api/strategies").contentType(MediaType.APPLICATION_JSON)
                .content(strategyPayload)).andExpect(status().isOk()).andReturn();
        String strategyId = firstJsonId(strategy.getResponse().getContentAsString());
        mockMvc.perform(get("/api/indicators/" + indicatorId + "/usage")).andExpect(status().isOk())
                .andExpect(jsonPath("$.strategies[0].id").value(strategyId))
                .andExpect(jsonPath("$.strategies[0].name").value("Uses RSI 6"));
        mockMvc.perform(delete("/api/indicators/" + indicatorId)).andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/strategies/" + strategyId)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/indicators/" + indicatorId)).andExpect(status().isOk());
        when(marketData.getKLineMap(any(Symbol.class), any(Period.class), anyLong(), anyLong()))
                .thenReturn(sampleKlines());
        mockMvc.perform(get("/api/indicators/series").param("symbol", "QQQ").param("start", "20240101")
                .param("end", "20240120").param("ids", "syssma20,sysrsi14,sysmacdsignal")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3))).andExpect(jsonPath("$[0].lines[0].values", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$[2].lines", hasSize(1)));
    }

    @Test
    void checksComboGroundingAndRejectsIndicatorCycles() throws Exception {
        String comboPayload = "{\"name\":\"RSI plus\",\"kind\":\"COMBO\",\"formula\":\"rsi14 + 1\","
                + "\"inputs\":[{\"alias\":\"rsi14\",\"indicatorId\":\"sysrsi14\"}]}";
        mockMvc.perform(post("/api/indicators/check").contentType(MediaType.APPLICATION_JSON).content(comboPayload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.raw[0].id").value("sysrsi14"))
                .andExpect(jsonPath("$.raw[0].name").value("RSI(14)"));
        mockMvc.perform(get("/api/indicators")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='RSI plus')]", hasSize(0)));

        MvcResult first = mockMvc.perform(post("/api/indicators").contentType(MediaType.APPLICATION_JSON).content(comboPayload))
                .andExpect(status().isOk()).andReturn();
        String firstId = firstJsonId(first.getResponse().getContentAsString());
        mockMvc.perform(get("/api/indicators/" + firstId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("RSI plus"));

        String nestedPayload = "{\"name\":\"Nested RSI\",\"kind\":\"COMBO\",\"formula\":\"base + 1\","
                + "\"inputs\":[{\"alias\":\"base\",\"indicatorId\":\"" + firstId + "\"}]}";
        mockMvc.perform(post("/api/indicators/check").contentType(MediaType.APPLICATION_JSON).content(nestedPayload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.raw[0].id").value("sysrsi14"));
        MvcResult second = mockMvc.perform(post("/api/indicators").contentType(MediaType.APPLICATION_JSON).content(nestedPayload))
                .andExpect(status().isOk()).andReturn();
        String secondId = firstJsonId(second.getResponse().getContentAsString());
        String diamondPayload = "{\"name\":\"Shared RSI\",\"kind\":\"COMBO\",\"formula\":\"left + right\","
                + "\"inputs\":[{\"alias\":\"left\",\"indicatorId\":\"" + firstId + "\"},"
                + "{\"alias\":\"right\",\"indicatorId\":\"" + secondId + "\"}]}";
        mockMvc.perform(post("/api/indicators/check").contentType(MediaType.APPLICATION_JSON).content(diamondPayload))
                .andExpect(status().isOk()).andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.raw[0].id").value("sysrsi14"));

        String cyclePayload = "{\"name\":\"RSI plus\",\"kind\":\"COMBO\",\"formula\":\"nested + 1\","
                + "\"inputs\":[{\"alias\":\"nested\",\"indicatorId\":\"" + secondId + "\"}]}";
        mockMvc.perform(post("/api/indicators/check").param("id", firstId).contentType(MediaType.APPLICATION_JSON)
                .content(cyclePayload)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("indicator reference cycle")));
        mockMvc.perform(put("/api/indicators/" + firstId).contentType(MediaType.APPLICATION_JSON).content(cyclePayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("indicator reference cycle")));
        mockMvc.perform(get("/api/indicators/" + firstId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.inputs[0].indicatorId").value("sysrsi14"));

        mockMvc.perform(delete("/api/indicators/" + secondId)).andExpect(status().isOk());
        mockMvc.perform(delete("/api/indicators/" + firstId)).andExpect(status().isOk());
    }

    @Test
    void feeTemplatesCanBeListedAndUpdated() throws Exception {
        mockMvc.perform(get("/api/fee-templates")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(3))))
                .andExpect(jsonPath("$[?(@.id=='us-default')].feeMode").value("RATE"));

        MvcResult created = mockMvc.perform(post("/api/fee-templates").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"美股按笔\",\"market\":\"US\",\"feeMode\":\"FIXED\",\"feeValue\":1.5}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.feeMode").value("FIXED"))
                .andExpect(jsonPath("$.feeValue").value(1.5)).andReturn();
        String id = firstJsonId(created.getResponse().getContentAsString());
        mockMvc.perform(put("/api/fee-templates/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"美股按笔\",\"market\":\"US\",\"feeMode\":\"FIXED\",\"feeValue\":2}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.feeValue").value(2.0));
        mockMvc.perform(delete("/api/fee-templates/" + id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/fee-templates/" + id)).andExpect(status().isNotFound());
    }

    private String createRsiStrategy(String name) throws Exception {
        String payload = "{"
                + "\"name\":\"" + name + "\","
                + "\"indicators\":[{\"id\":\"rsi6\",\"type\":\"RSI\",\"period\":6}],"
                + "\"entry\":{\"type\":\"lt\",\"left\":\"rsi6\",\"right\":30},"
                + "\"exit\":{\"type\":\"gt\",\"left\":\"rsi6\",\"right\":70}"
                + "}";
        MvcResult created = mockMvc.perform(post("/api/strategies").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk()).andReturn();
        return firstJsonId(created.getResponse().getContentAsString());
    }

    private static String firstJsonId(String body) {
        int start = body.indexOf("\"id\":\"");
        if (start < 0) {
            throw new AssertionError(body);
        }
        start += 6;
        return body.substring(start, body.indexOf('"', start));
    }

    private static Map<Long, Candle> liveKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long end = System.currentTimeMillis();
        for (int i = 0; i < 8; i++) {
            long timestamp = end - (7 - i) * 3600_000L;
            BigDecimal close = DecimalUtils.of(100 + i);
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000)));
        }
        return klines;
    }

    @Test
    void managesSymbols() throws Exception {
        jdbc.update("DELETE FROM symbol WHERE symbol = ?", "ZZAPITEST");
        symbols.loadFromDatabase();
        mockMvc.perform(post("/api/symbols").contentType(MediaType.APPLICATION_JSON).content(
                "{\"symbol\":\"ZZAPITEST\",\"base\":\"ZZ\",\"quote\":\"USD\",\"source\":\"BINANCE\",\"periods\":[\"1d\"],\"enabled\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.symbol").value("ZZAPITEST"))
                .andExpect(jsonPath("$.periods[0]").value("1d")).andExpect(jsonPath("$.enabled").value(true));
        mockMvc.perform(get("/api/symbols")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.symbol=='ZZAPITEST')].source").value("BINANCE"));
        mockMvc.perform(put("/api/symbols/ZZAPITEST").contentType(MediaType.APPLICATION_JSON)
                .content("{\"base\":\"ZZ\",\"quote\":\"USDT\",\"source\":\"BINANCE\",\"periods\":[\"1d\",\"1h\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quote").value("USDT"));
        mockMvc.perform(put("/api/symbols/ZZAPITEST").contentType(MediaType.APPLICATION_JSON)
                .content("{\"base\":\"ZZ\",\"quote\":\"USDT\",\"source\":\"BINANCE\",\"periods\":[\"1d\",\"1h\"],\"enabled\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        mockMvc.perform(get("/api/symbols")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.symbol=='ZZAPITEST')]").isEmpty());
        mockMvc.perform(get("/api/symbols?all=true")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.symbol=='ZZAPITEST')].enabled").value(false));
        mockMvc.perform(delete("/api/symbols/ZZAPITEST")).andExpect(status().isOk());
        mockMvc.perform(delete("/api/symbols/ZZAPITEST")).andExpect(status().isBadRequest());
    }

    private static Map<Long, Candle> sampleKlines() {
        Map<Long, Candle> klines = new LinkedHashMap<Long, Candle>();
        long start = DateUtils.getTimestamp("20240101");
        for (int i = 0; i < 20; i++) {
            long timestamp = start + i * 86_400_000L;
            BigDecimal close = DecimalUtils.of(100 - i);
            klines.put(timestamp, new Candle(timestamp, close, DecimalUtils.add(close, DecimalUtils.ONE),
                    DecimalUtils.subtract(close, DecimalUtils.ONE), close, DecimalUtils.of(1000)));
        }
        return klines;
    }
}
