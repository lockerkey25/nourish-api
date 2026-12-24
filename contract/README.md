# API contract (golden responses)

Recorded behaviour of the **Python/FastAPI** backend, used as the acceptance test for the Spring Boot rewrite.

## What's here
| Path | Purpose |
|---|---|
| `capture.sh` | Starts the Python API in **mock mode** on a temp DB, calls every endpoint, writes the results |
| `responses/NN-name.json` | `{ "status": <http code>, "body": <json> }`, keys sorted so diffs are stable |
| `CAPTURED_ON` | Date of capture (see "Dates" below) |

47 captures: reads, input-validation/error cases, then a write flow (check-before → analyze → confirm → weight → supplements → dev resets).
Numbering is the call order, and **later files depend on earlier writes** (e.g. `35-meal-1-after-confirm`).

## Re-capturing
```bash
# one-time: a venv with the backend deps (in the dir that holds app/)
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
contract/capture.sh
git diff --stat contract/       # on unchanged code, only date-dependent files should differ
```
`capture.sh` looks for `legacy-python/` first (planned layout), else the repo root; override with `BACKEND_DIR`.
It forces `NOURISH_MODE=mock` and an empty `GEMINI_API_KEY`, so it never calls Gemini even if a real `.env` exists.

## What "the same" means
1. **Status codes** must match exactly.
2. **Success bodies** must match (compare as JSON, not text; ignore key order).
3. **Error bodies:** the mobile app only reads `body.detail` (`nourish-app/src/api.ts`, `request()`), as a string or JSON-stringified. Spring's `ProblemDetail` also has a `detail` string, so match the **status and `detail` text** for the hand-written errors (e.g. `weight_kg must be between 30 and 200`). FastAPI's automatic 422 validation bodies (`detail` is a list with `loc`/`msg`/`type`) are framework-specific. Don't try to clone them; matching the status is enough.

## Dates
The seeded 30-day history and "today's meals" are relative to the day the DB was created, so responses contain dates like `2026-12-11` (see `CAPTURED_ON`).
For the Spring comparison, either (a) inject a fixed `Clock` set to the `CAPTURED_ON` date in tests, or (b) re-run `capture.sh` and the Spring app on the same day. Option (a) is the right habit.

## Known determinism notes
- Verified: two consecutive runs produce byte-identical files.
- IDs come from SQLite autoincrement on a fresh DB; Spring/Postgres must be seeded so the same rows get the same ids (use the dumped seed, not a re-implemented generator. Java's `Random(42)` differs from Python's).
- Mock-mode text such as `(mock) Gemini was not called…` is part of the contract. Port `_mock()` faithfully.

## Deliberate differences

Java now does something Python did not. The recordings stay as Python gave them.

- `summary.severe_alerts` can contain `"Weight loss"` (5% or more within 30 days). The comparison
  removes that one entry; `WeightTrendTest` and `WeightAlertRouteTest` check it instead.
