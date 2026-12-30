# System Architecture & API Reference

## 1. High-Level Architecture

```
+-------------------------------------------------------------------+
|                     React + Vite + Tailwind CSS                   |
|  Landing | Auth | Multilingual Chat | Support | Profile | Admin   |
|  Web Speech API (Mic STT / TTS Playback) | Axios + JWT Interceptor|
+---------------------------------+---------------------------------+
                                  | REST / JSON (CORS + Bearer JWT)
                                  v
+-------------------------------------------------------------------+
|                   Spring Boot 3.3.5 (Java 21)                     |
|  SecurityConfig + JwtAuthenticationFilter + Role-Based Auth       |
|  Controllers -> Services -> Spring Data JPA Repositories          |
|                                                                   |
|  RAG, Streaming & Multilingual Pipeline:                           |
|  - GreetingService (Natural conversational greetings)             |
|  - KnowledgeRouterService (10 intents: GREETING/MATH/CODING/LOGIC/|
|    TRANSLATION/SUMMARIZATION/DOCUMENT_RAG/WEB_SEARCH/HYBRID/GEN)  |
|  - MathEvaluationService (Instant arithmetic/percentage/discount) |
|  - UserMemoryService (Cross-chat memory with secret filtering)    |
|  - LanguageDetectionService (Unicode script + code-mix heuristics)|
|  - MixedLanguageService (100+ EN/TA/HI/TE/ML & code-mix glossary) |
|  - BhashiniService (ULCA/Dhruva NMT, ASR, TTS + pipeline cache)   |
|  - EmbeddingService (128-dim semantic concept/trigram + LLM embed)|
|  - DocumentProcessingService (PDFBox 3.0.5 + SHA-256 dedup)       |
|  - RetrievalService (Hybrid Semantic + BM25/IDF + QueryCache)     |
|  - ContradictionDetectorService (Cross-document conflict checks)  |
|  - LlmAnswerService (SSE Streaming + Qwen3 thinking isolation)    |
|  - WebSearchService (Tavily / Serper / Wikipedia public fallback) |
+---------------------------------+---------------------------------+
                                  | JDBC / Hibernate
                                  v
+-------------------------------------------------------------------+
|                   MySQL / MariaDB (utf8mb4)                       |
|  roles, users, user_roles, supported_languages, conversations,    |
|  messages, user_memories, knowledge_documents, document_chunks,   |
|  feedback, support_requests, activity_logs, faq_entries,          |
|  chatbot_settings                                                 |
+-------------------------------------------------------------------+
```

## 2. REST API Endpoints

### Public & Health
- `GET /api/health` — Backend liveness status
- `GET /api/system/status` — Non-sensitive runtime mode flags (`bhashiniConfigured`, `llmConfigured`, `allowUserDocumentUpload=false`)
- `GET /api/languages/public` — Active supported languages (`en`, `ta`, `hi`, `te`, `ml`)
- `GET /api/faqs/public` — Active verified FAQs

### Authentication
- `POST /api/auth/register` — Register a `ROLE_USER` account with BCrypt hashing (blocks reserved bootstrap admin email)
- `POST /api/auth/login` — Authenticate Admin or User and receive JWT Bearer token + role list
- `GET /api/auth/me` — Fetch current authenticated user summary

### User Profile
- `GET /api/user/profile` — Get profile details
- `PUT /api/user/profile` — Update name, primary language, and optional comparison language
- `POST /api/user/password` — Change password (verifies current BCrypt hash)

### Multilingual Chat, SSE Streaming & Personal Memory
- `POST /api/chat/ask` — Submit synchronous text/voice query; returns `MessageDto`.
- `POST /api/chat/ask/stream` — Server-Sent Events (`text/event-stream`) endpoint streaming `stage` (`routing`, `retrieving`, `thinking`, `streaming`), progressive `delta` tokens, and final persisted `complete` `MessageDto` with abort/cancellation propagation to Ollama.
- `GET /api/chat/conversations?q=` — List or search current user's conversations
- `POST /api/chat/conversations` — Create a new conversation
- `GET /api/chat/conversations/{id}` — Load messages (enforces ownership)
- `PUT /api/chat/conversations/{id}` — Rename or update conversation languages
- `DELETE /api/chat/conversations/{id}` — Delete conversation (enforces ownership)
- `GET /api/chat/conversations/{id}/export` — Download conversation as Markdown (`.md`)
- `POST /api/chat/extract-attachment` — Extract text from transient private user PDF/TXT/MD/CSV/JSON files without altering Admin KB
- `POST /api/chat/analyze-image` — Analyze image when `OLLAMA_VISION_MODEL` is configured (returns `VISION_MODEL_NOT_CONFIGURED` honestly otherwise)
- `GET /api/memory` / `POST /api/memory` / `PUT /api/memory/{id}` / `DELETE /api/memory/{id}` / `DELETE /api/memory` — View, add, edit, or delete cross-chat personal memories (passwords/Aadhaar/OTPs blocked)

### Speech, Feedback & Support Escalation
- `POST /api/speech/transcribe` — BHASHINI ASR integration (falls back cleanly to browser Web Speech Recognition notice when unconfigured)
- `POST /api/speech/synthesize` — BHASHINI TTS integration (falls back cleanly to browser SpeechSynthesis notice when unconfigured)
- `POST /api/feedback` — Submit `HELPFUL` / `NOT_HELPFUL` rating or report incorrect answer
- `GET /api/support` — List current user's support tickets
- `POST /api/support` — Create support escalation ticket

### Admin Only (`ROLE_ADMIN` required — returns `403 Forbidden` for `ROLE_USER`)
- `GET /api/admin/dashboard` — Aggregate stats, language breakdown, feedback counts, recent logs
- `GET /api/admin/users` — List all users
- `PATCH /api/admin/users/{id}/status` — Enable or disable user account
- `PUT /api/admin/users/{id}/roles` — Assign `ROLE_USER` / `ROLE_ADMIN`
- `GET /api/admin/documents` — List all uploaded/indexed documents
- `POST /api/admin/documents/upload` — Multipart PDF/TXT upload with `%PDF-` header check, SHA-256 duplicate detection, page extraction, and embedding indexing
- `POST /api/admin/documents/import-starter` — Import starter Education & Scholarship PDFs from `knowledge-base/`
- `GET /api/admin/documents/{id}/chunks` — Inspect extracted page chunks
- `PUT /api/admin/documents/{id}` — Update metadata or toggle verified status and re-index
- `POST /api/admin/documents/{id}/reindex` — Re-extract and re-index document chunks & embeddings
- `DELETE /api/admin/documents/{id}` — Delete document and stored file
- `GET /api/admin/languages` / `POST /api/admin/languages` / `PUT /api/admin/languages/{id}` — Manage supported languages
- `GET /api/admin/faqs` / `POST /api/admin/faqs` / `PUT /api/admin/faqs/{id}` / `DELETE /api/admin/faqs/{id}` — Manage verified FAQs
- `GET /api/admin/feedback` / `PUT /api/admin/feedback/{id}` — Review and resolve feedback
- `GET /api/admin/support` / `PUT /api/admin/support/{id}` — Respond to and resolve support requests
- `GET /api/admin/logs` — View system audit logs
- `GET /api/admin/settings` / `PUT /api/admin/settings` — Update runtime chatbot configuration
