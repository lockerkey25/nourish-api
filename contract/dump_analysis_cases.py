#!/usr/bin/env python3
"""Run Python's analysis.build_response on made-up AI answers and save both sides.

The mock AI always gives the same tidy answer, but a real one will not. These scenarios cover
the awkward cases: foods the AI did not see or skipped, percents that are out of range or not a
multiple of 5, duplicate or unknown ids, blurry photos, and extra foods that trigger an alert.
For each scenario it writes NAME.raw.json (what the AI said, in the saved format) and
NAME.expected.json (what Python builds from it). The Java AnalysisBuilder must give the same.

Usage (from the repo root):
    legacy-python/.venv/bin/python contract/dump_analysis_cases.py
"""
import datetime as _dt
import json
import os
import sqlite3
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src" / "test" / "resources" / "analysis"
CAPTURED_ON = _dt.date.fromisoformat((ROOT / "contract" / "CAPTURED_ON").read_text().strip())


class FixedDate(_dt.date):
    @classmethod
    def today(cls):
        return cls(CAPTURED_ON.year, CAPTURED_ON.month, CAPTURED_ON.day)


tmp = Path(tempfile.mkdtemp()) / "seed.db"
os.environ["NOURISH_DB"] = str(tmp)
sys.path.insert(0, str(ROOT / "legacy-python"))
from app import analysis, db  # noqa: E402
from app.schemas import TrayAnalysis  # noqa: E402

db.date = FixedDate
db.init_db()
conn = sqlite3.connect(tmp)
conn.row_factory = sqlite3.Row


def est(item_id, visible=True, percent=50, confidence="high", obs="obs"):
    return {"menu_item_id": item_id, "visible_in_before": visible, "before_description": "b",
            "after_description": "a", "percent_eaten": percent, "confidence": confidence, "observation": obs}


def raw(items, extras=(), same_tray=True, before="ok", after="ok", notes="n"):
    return {"before_inventory": "inv", "same_tray": same_tray, "before_quality": before,
            "after_quality": after, "items": list(items), "extra_items": list(extras), "notes": notes}


SCENARIOS = {
    # Meal 1 (resident 1; foods 7, 6, 10, 5). 87 rounds to 85, 6 was not seen, 10 got no estimate,
    # 5 is low confidence. Unknown food 99 and a repeated estimate for 7 are dropped.
    "mixed-meal-1": (1, raw(
        [est(7, percent=87), est(7, percent=10), est(6, visible=False, percent=0), est(5, percent=100, confidence="low"),
         est(99, percent=40)],
        extras=[{"name": "salt packet", "food_group": "other", "percent_eaten": 3, "confidence": "medium"}])),
    # Meal 4 (resident 2, fish allergy, soft texture). Different trays, blurry and dark photos, and a
    # tuna sandwich that is not on the menu, which the rules must flag as an allergy.
    "blurry-extra-allergen": (4, raw(
        [est(9, percent=62), est(11, percent=-3), est(17, percent=102, confidence="medium")],
        extras=[{"name": "tuna sandwich", "food_group": "protein", "percent_eaten": 47, "confidence": "high"},
                {"name": "ketchup", "food_group": "other", "percent_eaten": 12, "confidence": "low"}],
        same_tray=False, before="blurry", after="too_dark")),
    # Everything seen, exact multiples of 5: the plain case, with half-way values (12.5 is not possible
    # for an int, but 2, 7 and 13 sit next to a multiple of 5).
    "plain-meal-6": (6, raw([est(i, percent=p) for i, p in zip([], [])])),
}

OUT.mkdir(parents=True, exist_ok=True)
for name, (meal_id, raw_answer) in SCENARIOS.items():
    meal = db.get_meal(conn, meal_id)
    resident = db.get_resident(conn, meal["resident_id"])
    if name == "plain-meal-6":
        percents = [2, 7, 13, 48, 52, 97]
        raw_answer = raw([est(it["id"], percent=percents[i % len(percents)]) for i, it in enumerate(meal["items"])])
    tray = TrayAnalysis.model_validate(raw_answer)
    response = analysis.build_response(analysis_id=1, meal=meal, resident=resident, raw=tray, source="gemini", model="gemini-test")
    (OUT / f"{name}.raw.json").write_text(json.dumps({"meal_id": meal_id, "answer": raw_answer}, indent=1) + "\n")
    (OUT / f"{name}.expected.json").write_text(json.dumps(response.model_dump(mode="json"), indent=1, ensure_ascii=False) + "\n")
    print(name, "meal", meal_id, "->", len(response.items), "items,", len(response.review_reasons), "review reasons,", len(response.diet_alerts), "alerts")
