-- PostgreSQL schema.
CREATE TABLE IF NOT EXISTS backtest_job (
  id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  error TEXT,
  symbol TEXT,
  strategy_id TEXT,
  period TEXT,
  start_date TEXT,
  end_date TEXT,
  initial_balance NUMERIC,
  final_balance NUMERIC,
  return_pct NUMERIC,
  buy_hold_return_pct NUMERIC,
  fees NUMERIC,
  trade_count BIGINT,
  order_count BIGINT,
  win_count BIGINT,
  loss_count BIGINT,
  win_rate NUMERIC,
  max_drawdown_pct NUMERIC,
  fee_template_id TEXT,
  created_at BIGINT,
  updated_at BIGINT
);

CREATE TABLE IF NOT EXISTS backtest_order (
  job_id TEXT NOT NULL,
  order_id BIGINT NOT NULL,
  timestamp BIGINT,
  side TEXT,
  price NUMERIC,
  quantity NUMERIC,
  fee NUMERIC,
  PRIMARY KEY (job_id, order_id)
);

CREATE TABLE IF NOT EXISTS backtest_trade (
  job_id TEXT NOT NULL,
  trade_id BIGINT NOT NULL,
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
  PRIMARY KEY (job_id, trade_id)
);

CREATE TABLE IF NOT EXISTS paper_job (
  id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  symbol TEXT,
  strategy_id TEXT,
  period TEXT,
  poll_seconds BIGINT,
  initial_balance NUMERIC,
  balance NUMERIC,
  quantity NUMERIC,
  last_price NUMERIC,
  last_timestamp BIGINT,
  fees NUMERIC,
  return_pct NUMERIC,
  trade_count BIGINT,
  order_count BIGINT,
  fee_template_id TEXT,
  started_at BIGINT,
  updated_at BIGINT,
  ended_at BIGINT
);

CREATE TABLE IF NOT EXISTS paper_order (
  job_id TEXT NOT NULL,
  order_id BIGINT NOT NULL,
  timestamp BIGINT,
  side TEXT,
  price NUMERIC,
  quantity NUMERIC,
  fee NUMERIC,
  PRIMARY KEY (job_id, order_id)
);

CREATE TABLE IF NOT EXISTS paper_trade (
  job_id TEXT NOT NULL,
  trade_id BIGINT NOT NULL,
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
  PRIMARY KEY (job_id, trade_id)
);

CREATE TABLE IF NOT EXISTS strategy (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  spec_json TEXT NOT NULL,
  buy_pct NUMERIC,
  add_pct NUMERIC,
  sell_pct NUMERIC,
  max_position_pct NUMERIC,
  stop_loss_pct NUMERIC,
  take_profit_pct NUMERIC,
  trail_stop_pct NUMERIC,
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
  sort_order INTEGER NOT NULL,
  enabled INTEGER NOT NULL DEFAULT 1
);

ALTER TABLE symbol ADD COLUMN IF NOT EXISTS enabled INTEGER NOT NULL DEFAULT 1;

ALTER TABLE symbol ADD COLUMN IF NOT EXISTS display_name TEXT NOT NULL DEFAULT '';

CREATE TABLE IF NOT EXISTS fee_template (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  market TEXT NOT NULL,
  fee_mode TEXT NOT NULL,
  fee_value NUMERIC NOT NULL,
  created_at BIGINT,
  updated_at BIGINT
);

CREATE TABLE IF NOT EXISTS account (
  id BIGSERIAL PRIMARY KEY,
  username TEXT NOT NULL UNIQUE,
  password_hash TEXT NOT NULL,
  created_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS auth_token (
  token TEXT PRIMARY KEY,
  expires_at BIGINT NOT NULL,
  created_at BIGINT,
  account_id BIGINT
);

ALTER TABLE auth_token ADD COLUMN IF NOT EXISTS created_at BIGINT;

ALTER TABLE auth_token ADD COLUMN IF NOT EXISTS account_id BIGINT;

UPDATE auth_token
SET created_at = expires_at - 86400000
WHERE created_at IS NULL OR created_at >= expires_at;

CREATE INDEX IF NOT EXISTS auth_token_expires_at ON auth_token (expires_at);

CREATE INDEX IF NOT EXISTS auth_token_created_at ON auth_token (created_at);

CREATE INDEX IF NOT EXISTS auth_token_account_id ON auth_token (account_id);
