#!/usr/bin/env python3
"""Dump a Nethuns SQLite database as PostgreSQL INSERT statements.

Usage: python3 scripts/sqlite_to_postgres.py alpha/nethuns.db | psql -v ON_ERROR_STOP=1 -d nethuns
Tables are created from schema.sql. Existing target tables must be empty.
"""
import math
import os
import sqlite3
import sys

SCHEMA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "resources",
                      "schema.sql")
TABLES = ["report", "backtest_order", "backtest_job", "strategy", "indicator", "paper_session", "paper_order",
          "paper_position", "symbol", "fee_template"]


def literal(value):
    if value is None:
        return "NULL"
    if isinstance(value, int):
        return str(value)
    if isinstance(value, float):
        if math.isinf(value):
            return "'Infinity'" if value > 0 else "'-Infinity'"
        return repr(value)
    if isinstance(value, str):
        return "'" + value.replace("'", "''") + "'"
    raise ValueError("unsupported value type: %s" % type(value).__name__)


def main():
    if len(sys.argv) != 2 or not os.path.isfile(sys.argv[1]):
        sys.exit(__doc__)
    db = sqlite3.connect("file:%s?mode=ro" % os.path.abspath(sys.argv[1]), uri=True)
    existing = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    with open(SCHEMA, encoding="utf-8") as schema:
        ddl = schema.read()
    out = ["SET client_encoding = 'UTF8';", "SET standard_conforming_strings = on;", "BEGIN;", ddl]
    for table in TABLES:
        if table not in existing:
            continue
        out.append("DO $$ BEGIN IF EXISTS (SELECT 1 FROM %s) THEN "
                   "RAISE EXCEPTION 'target table %s is not empty'; END IF; END $$;" % (table, table))
        cursor = db.execute("SELECT * FROM %s" % table)
        columns = ", ".join('"%s"' % column[0] for column in cursor.description)
        count = 0
        for row in cursor:
            out.append("INSERT INTO %s (%s) VALUES (%s);" % (table, columns, ", ".join(map(literal, row))))
            count += 1
        print("%s: %d rows" % (table, count), file=sys.stderr)
    out.append("COMMIT;")
    sys.stdout.buffer.write(("\n".join(out) + "\n").encode("utf-8"))


if __name__ == "__main__":
    main()
