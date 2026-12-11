#!/usr/bin/env bash
# Capture the Python API's behaviour as "golden" JSON files (characterization tests).
#
# Starts the FastAPI backend in MOCK mode on a throwaway port with a throwaway database,
# calls every endpoint (reads, error cases, then the write flow), and saves
#   { "status": <http code>, "body": <json> }   to contract/responses/NN-name.json
#
# The Spring Boot rewrite must produce the same status + body. Re-running this script on
# unchanged code must produce identical files (check: run twice, `git diff --stat`).
#
# Usage:  contract/capture.sh            (from anywhere)
# Env:    BACKEND_DIR  dir containing app/ and .venv/ (default: ./legacy-python if present, else repo root)
#         PORT         port to use (default 8765)
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(dirname "$HERE")"
if [ -z "${BACKEND_DIR:-}" ]; then
  if [ -d "$ROOT/legacy-python" ]; then BACKEND_DIR="$ROOT/legacy-python"; else BACKEND_DIR="$ROOT"; fi
fi
PORT="${PORT:-8765}"
BASE="http://127.0.0.1:$PORT"
OUT="$HERE/responses"
WORK="$(mktemp -d)"

PY="$BACKEND_DIR/.venv/bin/python"
[ -x "$PY" ] || { echo "No venv at $BACKEND_DIR/.venv. Create it first (see contract/README.md)." >&2; exit 1; }
if curl -s -o /dev/null "$BASE/api/health"; then
  echo "Port $PORT is already in use; set PORT=<other>." >&2; exit 1
fi

rm -rf "$OUT"; mkdir -p "$OUT"
date +%F > "$HERE/CAPTURED_ON"      # seeded history is relative to "today", so record the date

# --- start the backend: mock mode, empty key (so a real .env can never trigger live Gemini calls), temp DB
cd "$BACKEND_DIR"
NOURISH_MODE=mock GEMINI_API_KEY= NOURISH_DB="$WORK/nourish.db" \
  "$BACKEND_DIR/.venv/bin/uvicorn" app.main:app --port "$PORT" --log-level warning >"$WORK/server.log" 2>&1 &
SERVER_PID=$!
trap 'kill "$SERVER_PID" 2>/dev/null || true; rm -rf "$WORK"' EXIT
for _ in $(seq 1 50); do curl -s -o /dev/null "$BASE/api/health" && break; sleep 0.2; done
curl -s "$BASE/api/health" | grep -q '"mode":"mock"' || { echo "Server not in mock mode / not up:"; cat "$WORK/server.log"; exit 1; }

N=0
# cap <name> <curl args...>   -> saves status+body; echoes the status
cap() {
  local name="$1"; shift
  N=$((N + 1))
  local file; file="$(printf '%s/%02d-%s.json' "$OUT" "$N" "$name")"
  local code
  code="$(curl -s -o "$WORK/body" -w '%{http_code}' "$@")"
  "$PY" -I - "$code" "$WORK/body" > "$file" <<'PYEOF'
import json, sys
code, path = int(sys.argv[1]), sys.argv[2]
raw = open(path, "rb").read().decode("utf-8", "replace")
try:
    body = json.loads(raw)
except ValueError:
    body = {"_non_json": raw}
print(json.dumps({"status": code, "body": body}, indent=2, sort_keys=True, ensure_ascii=False))
PYEOF
  printf '  %-34s %s\n' "$(basename "$file")" "$code"
}

echo "Capturing from mock-mode backend ($BACKEND_DIR) on $BASE"

# ---------- reads ----------
cap health                      "$BASE/api/health"
cap residents                   "$BASE/api/residents"
for r in 1 2 3; do cap "resident-$r-meals"      "$BASE/api/residents/$r/meals"; done
cap unlogged-breakfast          "$BASE/api/meals/unlogged?meal_type=breakfast"
cap unlogged-lunch              "$BASE/api/meals/unlogged?meal_type=lunch"
cap meal-1                      "$BASE/api/meals/1"
cap menu-items-all              "$BASE/api/menu-items"
for r in 1 2 3; do cap "menu-items-resident-$r" "$BASE/api/menu-items?resident_id=$r"; done
cap supplements                 "$BASE/api/supplements"
cap resident-1-supplements      "$BASE/api/residents/1/supplements"
cap resident-1-weight           "$BASE/api/residents/1/weight"
for r in 1 2 3; do cap "intake-history-resident-$r" "$BASE/api/residents/$r/intake-history"; done
cap intake-history-7days        "$BASE/api/residents/1/intake-history?days=7"
cap intake-history-days-0       "$BASE/api/residents/1/intake-history?days=0"      # clamped to 1
cap intake-history-days-500     "$BASE/api/residents/1/intake-history?days=500"    # clamped to 90
cap health-assessment-resident-1 "$BASE/api/residents/1/health-assessment"

# ---------- error cases (status codes and messages are part of the contract) ----------
cap err-meals-unknown-resident  "$BASE/api/residents/999999/meals"
cap err-unknown-meal            "$BASE/api/meals/999999"
cap err-weight-too-low          -X POST -H 'Content-Type: application/json' -d '{"weight_kg": 10}' "$BASE/api/residents/1/weight"
cap err-weight-unknown-resident -X POST -H 'Content-Type: application/json' -d '{"weight_kg": 70}' "$BASE/api/residents/999999/weight"
cap err-confirm-wrong-items     -X POST -H 'Content-Type: application/json' -d '{"items":[{"menu_item_id":1,"percent_eaten":50}]}' "$BASE/api/meals/1/confirm"
cap err-confirm-percent-101     -X POST -H 'Content-Type: application/json' -d '{"items":[{"menu_item_id":1,"percent_eaten":101}]}' "$BASE/api/meals/1/confirm"
cap err-analyze-missing-files   -X POST "$BASE/api/meals/1/analyze"

# ---------- write flow on meal 1 (resident 1, breakfast) ----------
"$PY" -c "from PIL import Image; Image.new('RGB',(64,64),'white').save('$WORK/before.jpg'); Image.new('RGB',(64,64),'gray').save('$WORK/after.jpg')"
echo "not an image" > "$WORK/bad.jpg"

cap check-before                -X POST -F "before=@$WORK/before.jpg;type=image/jpeg" "$BASE/api/meals/1/check-before"
cap err-check-before-bad-image  -X POST -F "before=@$WORK/bad.jpg;type=image/jpeg"    "$BASE/api/meals/1/check-before"
cap analyze                     -X POST -F "before=@$WORK/before.jpg;type=image/jpeg" -F "after=@$WORK/after.jpg;type=image/jpeg" "$BASE/api/meals/1/analyze"
ANALYSIS_ID="$("$PY" -I -c 'import json,sys; print(json.load(open(sys.argv[1]))["analysis_id"])' "$WORK/body")"   # $WORK/body still holds the analyze response
cap err-analyze-bad-image       -X POST -F "before=@$WORK/bad.jpg;type=image/jpeg"    -F "after=@$WORK/after.jpg;type=image/jpeg" "$BASE/api/meals/1/analyze"

CONFIRM_BODY="$(curl -s "$BASE/api/meals/1" | "$PY" -I -c '
import json, sys
meal = json.load(sys.stdin)
aid = int(sys.argv[1])
items = [{"menu_item_id": it["id"], "percent_eaten": p} for it, p in zip(meal["items"], [100, 50, 25, 0, 75])]
print(json.dumps({"analysis_id": aid, "items": items}))' "$ANALYSIS_ID")"
cap confirm                     -X POST -H 'Content-Type: application/json' -d "$CONFIRM_BODY" "$BASE/api/meals/1/confirm"
cap meal-1-after-confirm        "$BASE/api/meals/1"
cap err-edit-confirmed-meal     -X PUT -H 'Content-Type: application/json' -d '{"menu_item_ids":[1,2]}' "$BASE/api/meals/1/items"
cap unlogged-breakfast-after    "$BASE/api/meals/unlogged?meal_type=breakfast"

# editing a not-yet-confirmed meal (resident 2, breakfast = meal 4)
cap meal-4-update-items         -X PUT -H 'Content-Type: application/json' -d '{"menu_item_ids":[9,11,17]}' "$BASE/api/meals/4/items"

cap log-weight                  -X POST -H 'Content-Type: application/json' -d '{"weight_kg": 71.5}' "$BASE/api/residents/1/weight"
cap log-weight-again-overwrites -X POST -H 'Content-Type: application/json' -d '{"weight_kg": 72.0}' "$BASE/api/residents/1/weight"
cap resident-1-weight-after     "$BASE/api/residents/1/weight"
cap log-supplements             -X POST -H 'Content-Type: application/json' -d '{"1": 2, "3": 1}' "$BASE/api/residents/1/supplements"
cap resident-1-supplements-after "$BASE/api/residents/1/supplements"
cap intake-history-resident-1-after-writes "$BASE/api/residents/1/intake-history"

# ---------- dev endpoints (demo-only; Spring will gate these behind a profile) ----------
cap dev-reset-meal              -X POST "$BASE/api/dev/reset-meal?resident_id=1&meal_type=breakfast"
cap dev-reset-weight            -X POST "$BASE/api/dev/reset-weight"
cap dev-reset-supplements       -X POST "$BASE/api/dev/reset-supplements"

echo "Saved $N responses to $OUT (captured on $(cat "$HERE/CAPTURED_ON"))"
