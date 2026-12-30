# Language Agnostic Chatbot
### An Intelligent Multilingual Assistant with Context-Aware Voice Interaction and Verified Information Retrieval

A full-stack, role-secured final-year software engineering project built with **Java 21**, **Spring Boot 3.3.5**, **Spring Security + JWT**, **MySQL**, and **React + Vite + Tailwind CSS**.

---

## 1. Project Overview
Users frequently search for official Education and Government Scholarship guidelines in regional or code-mixed languages (Tamil, Hindi, Telugu, Malayalam, Tanglish, Hinglish) while official PDFs are published primarily in English. **Language Agnostic Chatbot** combines automatic language & code-mix detection, hybrid semantic + lexical Retrieval-Augmented Generation (RAG), page-level PDF indexing, optional BHASHINI & LLM integration, and strict role-based security.

### Intelligent Knowledge Routing (Ten Intent Pipelines)
`KnowledgeRouterService` inspects each incoming query and conversation context to choose the right knowledge source without mixing irrelevant scholarship PDFs into general questions:
1. **Verified Knowledge Base (`DOCUMENT_RAG` -> `VERIFIED` / `PARTIAL`)**: Scholarship, fellowship, education scheme, or uploaded-PDF queries route to the **Verified Local RAG** pipeline over the starter corpus of 10 official Government of India `.gov.in` PDFs (`knowledge-base/`) plus Admin-uploaded PDFs, showing exact document names, page numbers, and relevance scores.
2. **Deterministic Mathematics (`MATHEMATICS` -> Instant Verified Result)**: Arithmetic expressions, square roots, percentages, and discounts (`What is 2 + 3?`, `₹800 with a 15% discount`) are evaluated deterministically by `MathEvaluationService` in <100 ms with step-by-step workings, while conceptual math problems route to the LLM math tutor.
3. **Coding & Logical Reasoning (`CODING`, `LOGICAL_REASONING`)**: Programming, debugging, algorithm, Java (`Scanner` / `class Main`), Python, SQL, and syllogism queries receive concise code-first or proof-first answers.
4. **General AI, Translation & Summarization (`GENERAL_AI`, `TRANSLATION`, `SUMMARIZATION`)**: Everyday knowledge, writing, science, career prep, and follow-up questions use configured local Ollama (`qwen3:4b`) or cloud LLM (`gemini`, `openai`, `groq`, or `openai-compatible`) with cross-chat personal memory (`/api/memory`) and strict `<think>` separation.
5. **Current Web Search (`WEB_SEARCH` -> `EXTERNAL_SOURCE`)**: Time-sensitive or current-year queries route to **Tavily** or **Serper** (when `SEARCH_API_KEY` is set) or public **Wikipedia** fallback for encyclopedic topics, returning clickable source links.
6. **Hybrid Multi-Source (`HYBRID_MULTI_SOURCE` -> `HYBRID`)**: Queries needing both verified scholarship guidelines and current updates combine document excerpts and web results while separating their origins.
7. **Greeting / Assistant (`GREETING` -> `CONVERSATIONAL`)**: Greetings and introductions (`Hi, I am Swetha`) respond instantaneously and naturally without unnecessary PDF retrieval.

### Real-Time SSE Streaming & Cross-Chat Memory
- **Progressive Token Streaming (`POST /api/chat/ask/stream`)**: Emits live SSE `stage` (`routing`, `retrieving`, `thinking`, `streaming`), `delta`, and `complete` events, while filtering Ollama Qwen3 thinking blocks (`message.thinking`, `<think>...</think>`, and planning monologues) so only clean final answers stream to the UI. Stopping generation aborts both the browser `fetch` stream and the upstream Ollama HTTP stream.
- **Persistent Personal Memory (`GET/POST/PUT/DELETE /api/memory`)**: Stores safe user preferences (e.g., preferred name, study goals) in MySQL (`user_memories`) across New Chats, automatically blocks sensitive keywords/IDs (passwords, Aadhaar, OTPs, 10–16 digit numbers), and can be viewed, added, or cleared from **Profile & Preferences**.

---

## 2. Technology Stack
- **Frontend**: React 18, Vite 6, Tailwind CSS 4, Axios, React Router 6, Lucide Icons
- **Backend**: Java 21, Spring Boot 3.3.5, Spring Security, JJWT 0.12.6, Spring Data JPA / Hibernate, Apache PDFBox 3.0.5, Maven
- **Database**: MySQL 8.0+ / MariaDB 10.4+ (`utf8mb4` character set)
- **External Integrations (Optional)**: BHASHINI ULCA/Dhruva APIs (NMT, ASR, TTS), Gemini / OpenAI-compatible LLM, Wikipedia Public REST API, Browser Web Speech API

---

## 3. Strict Role-Based Access Control
| Capability | USER | ADMIN |
| :--- | :---: | :---: |
| Registration (auto-assigned `ROLE_USER` only) | Yes | No public signup |
| Multilingual Chat, Follow-ups, Greetings, History, Export | Yes | Yes |
| Voice Input & Voice Output (Play/Pause/Stop) | Yes | Yes |
| Feedback & Support Escalation | Yes | Yes |
| Upload / View / Update / Re-index / Delete PDFs | **No (HTTP 403)** | **Yes** |
| Admin Dashboard, Users, Feedback, Languages, Logs, Settings | **No (HTTP 403)** | **Yes** |

- All PDF endpoints (`/api/admin/documents/**` and `/api/documents/**`) and Admin APIs (`/api/admin/**`) are strictly protected by Spring Security (`hasRole("ADMIN")`) and `@PreAuthorize("hasRole('ADMIN')")`.
- User accounts receive **HTTP 403 Forbidden** if they manually invoke Admin or PDF upload APIs.

---

## 4. Folder Structure
```text
Language-Agnostic-Chatbot/
├── backend/                  # Spring Boot 3.3.5 + Java 21 REST API
├── frontend/                 # React + Vite + Tailwind CSS SPA
├── database/
│   ├── schema.sql            # MySQL DDL (utf8mb4, indexes, embeddings column)
│   └── seed.sql              # Roles, 5 supported languages, runtime settings
├── knowledge-base/           # 10 genuine official Education & Scholarship PDFs
├── documentation/
│   └── API_AND_ARCHITECTURE.md
├── .env.example              # Placeholder environment variables (no secrets)
├── .gitignore
└── README.md
```

---

## 5. Setup & Installation Instructions

### Prerequisites
- **Java JDK 21+**
- **Apache Maven 3.9+**
- **Node.js 18+** and **npm 9+**
- **MySQL 8.0+** or **MariaDB 10.4+** running on port `3306`
- **Ollama** (recommended for local AI): Download from [ollama.com](https://ollama.com) and run `ollama pull qwen3:4b`

### Step 1: MySQL Database Configuration
Initialize the database schema and seed data:
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/seed.sql
```
*(Omit `-p` if your local MySQL root account uses no password.)*

### Step 2: Environment Variables
Copy `.env.example` to `.env` (or export variables in your terminal before starting the backend):
```bash
cp .env.example .env
```

### Step 3: Secure One-Time Admin Bootstrap
No administrator password is hardcoded in source code or `application.yml`. To create the single initial Administrator account on first launch:
1. Set environment variables before starting the backend:
   ```powershell
   $env:APP_ADMIN_EMAIL = "<your-admin-email>"
   $env:APP_ADMIN_PASSWORD = "<your-initial-admin-password>"
   $env:APP_ADMIN_NAME = "System Administrator"
   ```
2. Start the backend. `DataInitializer` hashes the password with **BCrypt**, creates the single `ROLE_ADMIN` account, and sets `initial_admin_bootstrapped = true` in `chatbot_settings`.
3. Once created, **one-time bootstrap is permanently disabled**—subsequent restarts will not create another admin, and `/api/auth/register` blocks normal registration from claiming the reserved admin email.
4. **Changing the Initial Admin Password**: Sign in via the standard Login page (`/login`) with the Admin credentials, open **Profile & Languages** (`/profile`), and use the **Change Password** form (`POST /api/user/password`) to set a new private password.

### Step 4: Backend Setup & Execution
1. (Recommended) Ensure Ollama is running locally with `qwen3:4b` downloaded:
   ```bash
   ollama pull qwen3:4b
   ollama serve
   ```
   *(Ollama runs on `http://localhost:11434` by default. You can override `LLM_BASE_URL` / `LLM_MODEL` or set `LLM_PROVIDER=none` to run without Ollama.)*
2. Start the Spring Boot backend:
```bash
cd backend
mvn spring-boot:run
```
- The API runs on `http://localhost:8080`.
- On first startup (when `knowledge_documents` is empty), `StarterKnowledgeBaseService` automatically indexes the official Education & Scholarship PDFs from `knowledge-base/` with duplicate SHA-256 checking and 128-dimensional semantic embeddings stored in MySQL.

### Step 5: Frontend Setup & Execution
```bash
cd frontend
npm install
npm run dev
```
- The UI opens at `http://localhost:5173` (with Vite `/api` proxy to `http://localhost:8080`).

---

## 6. How to Use & Test Core Workflows
1. **Create a User Account**: Go to `/register`, enter your name, email, password, and preferred language (`en`, `ta`, `hi`, `te`, or `ml`). There is no Admin role selector—accounts automatically receive `ROLE_USER` and redirect to `/chat`.
2. **Log in as Admin**: Use the **same** `/login` page with your Admin email & password. Authenticated `ROLE_ADMIN` users automatically redirect to `/admin`.
3. **Upload / Manage PDFs (Admin Only)**: Open **Admin Console -> Documents** (`/admin/documents`). Upload official PDF files (validates `%PDF-` header, size <= 20 MB, and SHA-256 duplicate prevention). Track status (`UPLOADED` -> `PROCESSING` -> `INDEXED` / `FAILED`), inspect page chunks, or click **Re-index**.
4. **Test Multilingual & RAG Conversations**:
   - Send a greeting (`Hello!`, `Vanakkam`, `Namaste`) -> receives a natural conversational response without needing PDF sources.
   - Ask in English (`Who can apply for the PM-USP Central Sector Scholarship?`), Tamil (`உதவித்தொகை தகுதி மற்றும் தொகை என்ன?`), Hindi (`छात्रवृत्ति के लिए कौन आवेदन कर सकता है?`), or Tanglish (`scholarship epdi apply pannanum?`) -> receives structured bullet-point answers with document names, page numbers, confidence score, and response latency.
   - Ask follow-up questions in the same conversation (`What is the income limit?`) -> context from earlier messages is carried forward.
   - Ask an unrelated question (`What is the quantum schedule on Mars?`) -> returns `UNVERIFIED` / `Information Not Found` without fabricating citations.

---

## 7. External Integrations Configuration

### BHASHINI (Optional)
Register at `https://bhashini.gov.in/ulca` and set `BHASHINI_USER_ID`, `BHASHINI_API_KEY`, and `BHASHINI_PIPELINE_ID` in backend environment variables. If omitted, the app reports BHASHINI as unconfigured and uses built-in Unicode/code-mixed detection, cross-lingual concept retrieval, and browser Web Speech APIs without faking translations.

### Configurable AI / LLM Provider (Local Ollama Default + Optional Cloud LLMs)
The backend defaults to **Ollama** locally (`http://localhost:11434`, model `qwen3:4b`) with thinking tags automatically stripped so only clean final answers are displayed:
- **Local Ollama (Default — No API key required)**:
  1. Install Ollama and pull the model: `ollama pull qwen3:4b`
  2. Start Ollama (runs on `http://localhost:11434`)
  3. Customize via `LLM_PROVIDER=ollama`, `LLM_BASE_URL=http://localhost:11434` (or `OLLAMA_BASE_URL`), `LLM_MODEL=qwen3:4b` (or `OLLAMA_MODEL`), `OLLAMA_NUM_CTX=2048`, `OLLAMA_NUM_PREDICT=2048`, `LLM_TEMPERATURE=0.25`, and `LLM_TIMEOUT_SECONDS=240`.
- **Google Gemini**: `LLM_PROVIDER=gemini`, `LLM_API_KEY=<your-gemini-key>`, `LLM_MODEL=gemini-2.5-flash`
- **OpenAI**: `LLM_PROVIDER=openai`, `LLM_API_KEY=<your-openai-key>`, `LLM_MODEL=gpt-4o-mini`
- **Groq / OpenAI-Compatible**: `LLM_PROVIDER=groq` (or `openai-compatible` with `LLM_BASE_URL`), `LLM_API_KEY=<your-key>`, `LLM_MODEL=llama-3.3-70b-versatile`

Set `LLM_PROVIDER=none` to disable external/local LLMs and run strictly in **Verified Local RAG** mode. Missing credentials, unreachable Ollama instances, HTTP 401/403 invalid keys, HTTP 429 rate limits, and timeouts are surfaced cleanly without fake responses.

### Configurable Web Search API (Optional)
- Set `SEARCH_PROVIDER=tavily` (or `serper`) and `SEARCH_API_KEY=<your-search-key>` for real-time web search with official domain ranking (`.gov.in`, `.nic.in`, `.ac.in`, `.edu`, `.org`).
- When `SEARCH_PROVIDER=auto` and `SEARCH_API_KEY` is blank, the app clearly informs users that live web search is unconfigured (only using Wikipedia for encyclopedic queries when enabled, never claiming Wikipedia is real-time web search).

### Optional Local Image Understanding (Vision Model)
- `qwen3:4b` is text-only (`completion`, `tools`, `thinking`). Uploading an image in chat returns an honest capability message unless an Ollama vision model is configured.
- To enable image understanding and OCR locally:
  ```bash
  ollama pull qwen2.5vl:3b
  ```
  Then set `OLLAMA_VISION_MODEL=qwen2.5vl:3b` in `.env`.

### Privacy, File Q&A & Math Capabilities
- **Private Chat File Q&A**: Users can attach temporary `.pdf`, `.txt`, `.md`, `.csv`, or `.json` files (`POST /api/chat/extract-attachment`) directly in chat for private summarization/Q&A without modifying the Admin-only shared PDF knowledge base.
- **Conversation Memory & Privacy**: Users can rename conversations inline, toggle `Memory: On/Off` per session or in Profile, and erase all private conversation history (`DELETE /api/user/conversations`).
- **Deterministic Math Solver**: Arithmetic and percentage queries (`15% of 2400`, `(12 + 8) * 3 - sqrt(144)`) are verified numerically by `MathEvaluationService`.

---

## 8. Running Tests, Build & Database Backup

### Automated Tests & Production Build
- **Backend Unit & Integration Tests (`mvn test`)**:
  ```bash
  cd backend
  mvn test
  ```
  Verified suite: **12 tests passing, 0 failures** (`ChatAndAuthIntegrationTest`, `ContradictionDetectorServiceTest`, `KnowledgeRouterServiceTest`, `LanguageDetectionServiceTest`, `LlmAnswerServiceTest`, `MathEvaluationServiceTest`).
- **Frontend Production Build (`npm run build`)**:
  ```bash
  cd frontend
  npm run build
  ```
  Builds clean production assets into `frontend/dist/`.

### MySQL Backup & Recovery
Back up all users, conversations, memories, uploaded PDF metadata, and 313 indexed chunks safely:
```bash
mysqldump -u root -p --default-character-set=utf8mb4 language_agnostic_chatbot > lac_backup.sql
```
Restore from backup:
```bash
mysql -u root -p --default-character-set=utf8mb4 language_agnostic_chatbot < lac_backup.sql
```
Also back up uploaded PDF files from `APP_UPLOAD_DIR` (and starter PDFs in `knowledge-base/`).

---

## 9. Tested Capabilities & Known Limitations
- **Verified Working End-to-End with Live Ollama (`qwen3:4b`) + MySQL**:
  - Auth, JWT, BCrypt, `ROLE_USER` / `ROLE_ADMIN` separation (`403 Forbidden` enforced), and MySQL persistence (`10` PDFs, `313` chunks preserved).
  - SSE streaming (`/api/chat/ask/stream`), stop/cancel propagation, cross-chat persistent memory, conversation follow-ups, greetings, deterministic math (`< 100 ms`), logical reasoning, Java coding (`Scanner` + `class Main`), and PM-USP scholarship PDF RAG with exact page citations (`p.1`, `p.2`, `p.3`).
  - Multilingual live Ollama responses verified for **English (`en`)**, **Tamil (`ta`)**, and **Hindi (`hi`)** without thinking-tag leakage.
- **CPU Inference Latency & Indic Script Token Limits (`te` / `ml`)**: On CPU-only laptops (without dedicated GPU VRAM), `qwen3:4b` generates ~10–12 tokens/sec (`~15–120s` per query depending on complexity). **Telugu (`te`)** and **Malayalam (`ml`)** are accurately detected at input (`LanguageDetectionService`), but high subword token fragmentation in `qwen3:4b` caused internal `<think>` reasoning to hit the `2048` token ceiling (`EMPTY_RESPONSE`), so the backend returned an honest `UNVERIFIED` notice instead of corrupted text. Configuring a BHASHINI ULCA key or cloud LLM resolves Telugu/Malayalam generation.
- **Image Understanding on Text-Only Models**: `qwen3:4b` has no vision encoder; image upload checks `/api/tags` and returns `VISION_MODEL_NOT_CONFIGURED` until `OLLAMA_VISION_MODEL` (e.g., `qwen2.5vl:3b` or `llava`) is pulled and set (live vision model inference not tested without the vision model).
- **Web Search API & Browser Voice Hardware**: Live real-time search requires setting `SEARCH_PROVIDER=tavily|serper` and `SEARCH_API_KEY` (untested without API key; encyclopedic Wikipedia fallback is active). Browser Web Speech STT/TTS depends on Chromium browser APIs and OS voice packs and requires manual microphone/audio testing on target hardware.
- **Scanned Image-Only PDFs**: PDFs without embedded selectable text layers require OCR pre-processing before upload.
