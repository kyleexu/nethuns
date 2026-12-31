-- Shared by PostgreSQL and SQLite.
CREATE TABLE IF NOT EXISTS report (
  id TEXT PRIMARY KEY,
  file_name TEXT,
  relative_path TEXT NOT NULL UNIQUE,
  symbol TEXT,
  strategy TEXT,
  strategy_id TEXT,
  period TEXT,
  start_date TEXT,
  end_date TEXT,
  initial_balance NUMERIC,
  final_balance NUMERIC,
  return_pct NUMERIC,
  buy_hold_return_pct NUMERIC,
  trade_count BIGINT,
  order_count BIGINT,
  exported_at TEXT,
  modified_at BIGINT,
  payload_json TEXT NOT NULL,
  params_json TEXT,
  fees NUMERIC,
  win_count BIGINT,
  loss_count BIGINT,
  win_rate NUMERIC,
  max_drawdown_pct NUMERIC
);

CREATE TABLE IF NOT EXISTS backtest_job (
  id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  symbol TEXT,
  period TEXT,
  start_date TEXT,
  end_date TEXT,
  strategy TEXT,
  params_json TEXT,
  report_id TEXT,
  error TEXT,
  created_at BIGINT,
  updated_at BIGINT
);

CREATE TABLE IF NOT EXISTS paper_session (
  id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  symbol TEXT,
  strategy_id TEXT,
  period TEXT,
  poll_seconds BIGINT,
  balance NUMERIC,
  quantity NUMERIC,
  last_price NUMERIC,
  last_timestamp BIGINT,
  started_at BIGINT,
  updated_at BIGINT,
  ended_at BIGINT,
  initial_balance NUMERIC,
  fee_template_id TEXT,
  fee_template_name TEXT,
  fee_mode TEXT,
  fee_value NUMERIC,
  add_pct NUMERIC
);

CREATE TABLE IF NOT EXISTS backtest_order (
  report_id TEXT NOT NULL,
  order_index INTEGER NOT NULL,
  timestamp BIGINT,
  trade_date TEXT,
  side TEXT,
  price NUMERIC,
  quantity NUMERIC,
  PRIMARY KEY (report_id, order_index)
);

CREATE TABLE IF NOT EXISTS backtest_trade (
  report_id TEXT NOT NULL,
  trade_index INTEGER NOT NULL,
  buy_time BIGINT,
  sell_time BIGINT,
  buy_date TEXT,
  sell_date TEXT,
  buy_price NUMERIC,
  sell_price NUMERIC,
  quantity NUMERIC,
  profit NUMERIC,
  profit_rate NUMERIC,
  hold_days BIGINT,
  PRIMARY KEY (report_id, trade_index)
);

CREATE TABLE IF NOT EXISTS paper_order (
  session_id TEXT NOT NULL,
  order_id BIGINT NOT NULL,
  timestamp BIGINT,
  side TEXT,
  price NUMERIC,
  quantity NUMERIC,
  PRIMARY KEY (session_id, order_id)
);

CREATE TABLE IF NOT EXISTS paper_position (
  session_id TEXT NOT NULL,
  order_id BIGINT NOT NULL,
  price NUMERIC,
  quantity NUMERIC,
  buy_fee NUMERIC,
  timestamp BIGINT,
  PRIMARY KEY (session_id, order_id)
);

CREATE TABLE IF NOT EXISTS strategy (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  spec_json TEXT NOT NULL,
  created_at BIGINT,
  updated_at BIGINT
);

CREATE TABLE IF NOT EXISTS indicator (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  kind TEXT NOT NULL,
  spec_json TEXT NOT NULL,
  builtin INTEGER NOT NULL DEFAULT 0,
  created_at BIGINT,
  updated_at BIGINT
);

CREATE TABLE IF NOT EXISTS symbol (
  symbol TEXT PRIMARY KEY,
  base TEXT NOT NULL,
  quote TEXT NOT NULL,
  source TEXT NOT NULL,
  periods TEXT NOT NULL,
  sort_order INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS fee_template (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  market TEXT NOT NULL,
  fee_mode TEXT NOT NULL,
  fee_value NUMERIC NOT NULL,
  created_at BIGINT,
  updated_at BIGINT
);
