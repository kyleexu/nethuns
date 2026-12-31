CREATE TABLE IF NOT EXISTS report (
  id TEXT PRIMARY KEY,
  file_name TEXT,
  relative_path TEXT NOT NULL UNIQUE,
  symbol TEXT,
  start_date TEXT,
  end_date TEXT,
  initial_balance REAL,
  final_balance REAL,
  return_pct REAL,
  trade_count INTEGER,
  order_count INTEGER,
  exported_at TEXT,
  modified_at INTEGER,
  payload_json TEXT NOT NULL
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
  created_at INTEGER,
  updated_at INTEGER
);

CREATE TABLE IF NOT EXISTS paper_session (
  id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  symbol TEXT,
  poll_seconds INTEGER,
  balance REAL,
  quantity REAL,
  last_price REAL,
  last_timestamp INTEGER,
  started_at INTEGER,
  updated_at INTEGER
);

CREATE TABLE IF NOT EXISTS paper_order (
  session_id TEXT NOT NULL,
  order_id INTEGER NOT NULL,
  timestamp INTEGER,
  side TEXT,
  price REAL,
  quantity REAL,
  PRIMARY KEY (session_id, order_id)
);

CREATE TABLE IF NOT EXISTS paper_position (
  session_id TEXT NOT NULL,
  order_id INTEGER NOT NULL,
  price REAL,
  quantity REAL,
  buy_fee REAL,
  timestamp INTEGER,
  PRIMARY KEY (session_id, order_id)
);

CREATE TABLE IF NOT EXISTS strategy (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  spec_json TEXT NOT NULL,
  created_at INTEGER,
  updated_at INTEGER
);
