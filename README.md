# Task Manager API

A personal task management REST API built with Spring Boot 3 and Java 21. Supports full CRUD operations for tasks and includes an AI-powered endpoint that converts a plain-English description into a structured task using the [Groq](https://console.groq.com) inference API. A minimal HTML frontend is served directly by the application with no separate build step required.

---

## Prerequisites

| Requirement | Version | Notes |
|---|---|---|
| Java | 21 | Must be installed and on your `PATH` |
| Maven | — | Provided via the included `./mvnw` wrapper; no installation needed |
| Groq API key | — | Free at [console.groq.com](https://console.groq.com) |

---

## Running the Application

Export your Groq API key and start the server with a single command:

```bash
GROQ_API_KEY=gsk_your_key_here ./mvnw spring-boot:run
```

The server starts on **http://localhost:8080**.

| URL | Description |
|---|---|
| http://localhost:8080 | HTML frontend |
| http://localhost:8080/api/tasks | REST API base |
| http://localhost:8080/h2-console | H2 database console (JDBC URL: `jdbc:h2:mem:taskdb`) |

The database is in-memory and resets on each restart.

---

## API Reference

All endpoints are under `/api/tasks`. Requests and responses use `application/json`.

### Task schema

| Field | Type | Required | Values |
|---|---|---|---|
| `id` | number | — | Auto-assigned on creation |
| `title` | string | Yes | Any non-blank string |
| `description` | string | No | Free text |
| `dueDate` | string | No | ISO-8601 date: `YYYY-MM-DD` |
| `priority` | string | Yes | `LOW`, `MEDIUM`, `HIGH` |
| `status` | string | Yes | `TODO`, `IN_PROGRESS`, `DONE` |

---

### Get all tasks

```bash
curl http://localhost:8080/api/tasks
```

**Response — 200 OK**
```json
[
  {
    "id": 1,
    "title": "Fix login bug",
    "description": "Login button broken on mobile",
    "dueDate": "2026-06-30",
    "priority": "HIGH",
    "status": "TODO"
  }
]
```

---

### Get a task by ID

```bash
curl http://localhost:8080/api/tasks/1
```

**Response — 200 OK** (same schema as above)

**Response — 404 Not Found**
```json
{ "timestamp": "2026-05-18T01:00:00", "message": "Task not found with id: 1" }
```

---

### Create a task

```bash
curl -X POST http://localhost:8080/api/tasks \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Fix login bug",
    "description": "Login button broken on mobile",
    "dueDate": "2026-06-30",
    "priority": "HIGH",
    "status": "TODO"
  }'
```

**Response — 201 Created** (full task object with assigned `id`)

**Response — 400 Bad Request** (validation failure)
```json
{
  "timestamp": "2026-05-18T01:00:00",
  "message": "Validation failed",
  "errors": {
    "title": "Title must not be blank",
    "priority": "Priority must not be null"
  }
}
```

---

### Update a task

```bash
curl -X PUT http://localhost:8080/api/tasks/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Fix login bug — resolved",
    "description": "Patched in v2.1",
    "dueDate": "2026-06-30",
    "priority": "HIGH",
    "status": "DONE"
  }'
```

**Response — 200 OK** (updated task object)

---

### Delete a task

```bash
curl -X DELETE http://localhost:8080/api/tasks/1
```

**Response — 204 No Content**

---

### AI-powered task suggestion

```bash
curl -X POST http://localhost:8080/api/tasks/suggest \
  -H "Content-Type: application/json" \
  -d '{"description": "remind me to submit the quarterly report before Friday, it is urgent"}'
```

**Response — 200 OK**
```json
{
  "id": null,
  "title": "Submit Quarterly Report",
  "description": "Complete and submit the quarterly financial report to the finance team before the deadline.",
  "dueDate": "2026-05-22",
  "priority": "HIGH",
  "status": "TODO"
}
```

The suggested task is **not saved automatically**. Review the response and call `POST /api/tasks` with the returned fields to persist it. The HTML frontend handles this with a one-click "Use this task" button.

---

## How the AI Endpoint Works

`POST /api/tasks/suggest` accepts a plain-English description and returns a structured task object by calling the Groq chat completions API.

**Request flow:**

```
Client → POST /api/tasks/suggest
       → GroqAiSuggestionService
       → Groq API  (llama-3.1-8b-instant)
       → JSON content string extracted from response
       → Parsed into TaskResponse via Jackson
       → Returned to client (not persisted)
```

**System prompt design:**

The service sends a system prompt that instructs the model to return only a valid JSON object — no markdown, no surrounding text — with the exact fields `title`, `description`, `dueDate` (ISO-8601 or null), `priority` (`LOW`/`MEDIUM`/`HIGH`), and `status` (always `TODO`). Today's date is injected into the prompt at call time so the model can resolve relative dates such as "this Friday" or "end of next month" without additional tool calls.

`response_format: {"type": "json_object"}` is passed to Groq to guarantee valid JSON output. The service also defensively strips any markdown code fences from the response before parsing, since some models include them despite instructions.

**Why Groq?**

Groq was chosen for two reasons:

1. **Free tier** — A Groq API key is free with no credit card required. This makes the AI feature immediately usable for anyone evaluating this project.
2. **Fast inference** — The `llama-3.1-8b-instant` model runs at ~560 tokens per second on Groq's LPU hardware, making the suggestion endpoint feel near-instant compared to other hosted inference providers.

The AI service is placed behind an `AiSuggestionService` interface, so the Groq implementation can be swapped for any other provider (OpenAI, Anthropic, a local model) by adding a new `@Service` class and switching the active bean — no controller or test changes required.

---

## Running the Tests

```bash
./mvnw test
```

**Expected output:**

```
Tests run: 25, Failures: 0, Errors: 0, Skipped: 0

BUILD SUCCESS
```

A real Groq API key is **not required** to run the tests. The AI suggestion endpoint is tested by mocking `AiSuggestionService` with `@MockBean`, so no outbound HTTP calls are made.

### Test coverage summary

| Test class | Type | Tests | What is covered |
|---|---|---|---|
| `TaskServiceTest` | Unit (Mockito) | 9 | Every service method: mapping, 404 behaviour, delete guard |
| `TaskControllerIntegrationTest` | Integration (MockMvc + H2) | 13 | All 6 endpoints, 201/204/404/400 status codes, suggest mock |
| `GroqAiSuggestionServiceTest` | Unit (Mockito) | 3 | Network failure → `GroqApiException`, null response guard |

---

## Project Structure

```
src/
├── main/
│   ├── java/com/taskmanager/
│   │   ├── TaskManagerApplication.java
│   │   ├── config/        GroqConfig.java          (RestClient bean)
│   │   ├── controller/    TaskController.java
│   │   ├── dto/           TaskRequest, TaskResponse, SuggestRequest
│   │   ├── exception/     TaskNotFoundException, GroqApiException,
│   │   │                  GlobalExceptionHandler
│   │   ├── model/         Task, Priority, Status
│   │   ├── repository/    TaskRepository
│   │   └── service/       AiSuggestionService (interface)
│   │                      GroqAiSuggestionService, TaskService
│   └── resources/
│       ├── application.properties
│       └── static/index.html   (frontend, no build step)
└── test/
    └── java/com/taskmanager/
        ├── controller/    TaskControllerIntegrationTest
        └── service/       TaskServiceTest, GroqAiSuggestionServiceTest
```
