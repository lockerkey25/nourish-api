# Nourish: backend API

The backend for **Nourish**, a nutrition decline early-warning app for elderly care teams. The mobile app is in [nourish-app](https://github.com/lockerkey25/nourish-app). The project began as a hackathon prototype in [Nourish](https://github.com/lockerkey25/Nourish).

> This is a prototype that runs on made-up resident data. It is decision support, not a medical device or a diagnosis.

## Status: moving from FastAPI to Spring Boot

| Part | State |
|---|---|
| FastAPI backend (`legacy-python/`) | Working. **Run this one today.** |
| API contract (`contract/`) | Recorded: 47 responses from the Python API |
| Spring Boot rewrite (Java 21, PostgreSQL) | In progress. 1 of 20 routes is on `main` (`GET /api/health`). The diet rules are ported as plain Java and have no route yet. There is no database, nutrition maths or Gemini call in Java yet |
| Azure deployment | Planned |

The rewrite has to return the same status codes and response bodies as the Python API, so the mobile app keeps working unchanged. See [contract/README.md](contract/README.md) for what counts as "the same".

## Design principle

Rules decide what gets flagged. Gemini only describes what it sees and explains what the rules found, and staff confirm every AI estimate before it counts toward a resident's record.

## Running the current backend

You need Python 3.11 or later.

```bash
cd legacy-python
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
cp .env.example .env
.venv/bin/uvicorn app.main:app --host 0.0.0.0 --port 8000
```

On Windows, use `.venv\Scripts\` in place of `.venv/bin/`, and `copy` in place of `cp`.

- **Without a Gemini key** the server runs in mock mode and returns fake estimates, which is enough to try the app.
- **For real photo analysis**, add `GEMINI_API_KEY` to `.env`. Keys come from [Google AI Studio](https://aistudio.google.com/apikey).
- **API docs** are at `http://localhost:8000/docs`, and `/api/health` shows which mode is running.
- **To reset the demo data**, stop the server and run `.venv/bin/python reset_demo.py`.

The `/api/dev/*` endpoints are demo helpers with no authentication. Do not expose this server beyond local development or a short demo.

## Running the Java tests

You need Java 21. The Maven wrapper (`mvnw`) downloads Maven itself on first use.

```bash
./mvnw test -Dtest=HealthControllerTest   # the health route
./mvnw test -Dtest=DietRulesTest          # the diet rules, no Spring needed
./mvnw test                               # everything; needs Docker for the database test
```

Java code is in `src/main/java/com/nourish/`. The Java server is not ready to replace the Python one.

## Where things are

```
legacy-python/app/
  main.py         routes
  diet_rules.py   allergy, texture and sodium checks
  nutrition.py    nutrient math
  baselines.py    daily targets by age, sex and condition
  longterm.py     30-day trends and alerts
  gemini.py       AI calls and mock mode
  db.py           SQLite schema and seed data
contract/
  capture.sh      records the Python API's responses
  responses/      the recorded responses
```
