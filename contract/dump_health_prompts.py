#!/usr/bin/env python3
"""Write the three texts the Python backend sends to the AI for each resident's health review.

The live Gemini call reads these texts, so the Java version has to write them word for word the
same. This seeds a throwaway database with today frozen to the capture date (as dump_seed.py
does), builds the texts with the same code as main.py's health_assessment route, and saves them.

Usage (from the repo root):
    legacy-python/.venv/bin/python contract/dump_health_prompts.py > src/test/resources/prompts/health-prompts.json
"""
import datetime as _dt
import json
import os
import sqlite3
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CAPTURED_ON = _dt.date.fromisoformat((ROOT / "contract" / "CAPTURED_ON").read_text().strip())


class FixedDate(_dt.date):
    @classmethod
    def today(cls):
        return cls(CAPTURED_ON.year, CAPTURED_ON.month, CAPTURED_ON.day)


tmp = Path(tempfile.mkdtemp()) / "seed.db"
os.environ["NOURISH_DB"] = str(tmp)
sys.path.insert(0, str(ROOT / "legacy-python"))
from app import baselines, db, longterm  # noqa: E402

db.date = FixedDate
longterm.date = FixedDate
db.init_db()
conn = sqlite3.connect(tmp)
conn.row_factory = sqlite3.Row


def prompts(resident_id, days=30):
    """The same text-building code as health_assessment in main.py."""
    resident = db.get_resident(conn, resident_id)
    history = longterm.intake_history(conn, resident, days)
    profile = (
        f"Name: {resident['name']}\n"
        f"Sex: {resident['sex']}\n"
        f"Age group: {baselines.age_group(resident['dob'], FixedDate.today())} "
        f"(DOB {resident['dob']})\n"
        f"Height: {resident['height_cm']} cm\n"
        f"Conditions: {', '.join(resident['conditions']) or 'none recorded'}\n"
        f"Medications: {', '.join(m['name'] + ' ' + m['dose_per_day'] for m in resident['medications']) or 'none recorded'}"
    )
    avg = history["summary"]["average"]
    targets = history["targets"]
    lines = []
    for n in history["nutrients"]:
        a = avg.get(n)
        t = targets.get(n, {})
        lo, hi = t.get("min"), t.get("max")
        target_str = (
            f"{round(lo)}–{round(hi)}" if lo is not None and hi is not None
            else f"min {round(lo)}" if lo is not None
            else f"max {round(hi)}" if hi is not None
            else "no target"
        )
        lines.append(f"- {longterm.LABELS.get(n, n)}: avg {a if a is not None else 'no data'} (target {target_str})")
    weights = [w for w in history["weight_kg"] if w is not None]
    weight_trend = "no weight data"
    if len(weights) >= 2:
        delta = weights[-1] - weights[0]
        weight_trend = f"{weights[0]} kg → {weights[-1]} kg ({'+' if delta >= 0 else ''}{round(delta, 1)} kg over period)"
    signals = (
        f"Days fully logged: {history['summary']['days_with_full_logs']} of {days}\n"
        f"Meals under 25% eaten: {history['summary']['meals_missed']}\n"
        f"Weight trend: {weight_trend}"
    )
    return {"profile": profile, "nutrients": "\n".join(lines), "signals": signals}


print(json.dumps({str(r): prompts(r) for r in (1, 2, 3)}, ensure_ascii=False, indent=1))
