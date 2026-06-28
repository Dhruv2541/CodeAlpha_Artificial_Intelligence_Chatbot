# CognitiveBot Chatbot System

Run a local Natural Language Processing intent classifier and vector search RAG database to serve context-aware chatbot answers from custom FAQs.

---

## Quick Start

### 1. Launch the Services

Start the Java Spring Boot backend:
```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Start the React frontend:
```powershell
cd frontend
npm install
npm run dev
```

Open [http://localhost:5173](http://localhost:5173) in your browser.

### 2. Query the Chatbot via API

Send a query to the chat endpoint to retrieve classified intents and RAG references:

```bash
curl -X POST http://localhost:8085/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "What is your return policy?",
    "sessionId": "session-default",
    "provider": "local"
  }'
```

Response payload:
```json
{
  "response": "Based on my knowledge base, here is the best match I found:\n\n**Q: What is your return policy?**\n**A:** We offer a 30-day return policy on all unused items. You can request a return directly from your profile settings or by contacting support.",
  "sessionId": "session-default",
  "intent": "faq_1",
  "confidence": 0.95,
  "source": "Vector Search (Exact Match)",
  "retrievedFaqs": [
    {
      "faqId": 1,
      "question": "What is your return policy?",
      "similarityScore": 0.9512
    }
  ]
}
```

---

## Workflows

### 1. Adding and Auto-Indexing FAQs

Adding a new FAQ automatically trains the NLP model and builds a new vector embedding store index.

```bash
curl -X POST http://localhost:8085/api/faqs \
  -H "Content-Type: application/json" \
  -d '{
    "question": "What is your pricing?",
    "answer": "Our basic tier is free, and the premium tier is $15/month.",
    "category": "Billing"
  }'
```

### 2. Manual Re-Training and Indexing

Trigger manual re-training of the Apache OpenNLP categorizer and the LangChain4j vector store:

```bash
curl -X POST http://localhost:8085/api/faqs/train
```

### 3. Switch LLM Provider in the Request

Override the default local responder in the JSON payload by specifying `openai` or `ollama` as the provider:

```bash
curl -X POST http://localhost:8085/api/chat \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Explain RAG like I am five.",
    "sessionId": "session-default",
    "provider": "openai",
    "apiKey": "sk-proj-...",
    "modelName": "gpt-4o-mini"
  }'
```

---

## API Reference

### Chat Endpoints

#### `POST /api/chat`
Process a query and return classified intent, confidence scores, and retrieved references.

* **Request Body (`ChatRequest`)**:
  | Field | Type | Required | Description |
  | --- | --- | --- | --- |
  | `message` | String | Yes | User query string |
  | `sessionId` | String | No | Session ID for conversation tracking |
  | `provider` | String | No | LLM provider: `local`, `openai`, `ollama` |
  | `apiKey` | String | No | API Key for OpenAI integration |
  | `modelName` | String | No | Model name (e.g. `gpt-4o-mini` or `llama3`) |
  | `baseUrl` | String | No | Custom Ollama host URL |

* **Response Body (`ChatResponse`)**:
  Returns intent metrics, answer string, and matched sources.

#### `GET /api/chat/history/{sessionId}`
Retrieve the message history for a given session.

* **Response Body (`List<ChatMessageDto>`)**:
  | Field | Type | Description |
  | --- | --- | --- |
  | `role` | String | Sender role: `user` or `assistant` |
  | `content` | String | Content message body |
  | `timestamp` | Long | UNIX timestamp in milliseconds |

#### `DELETE /api/chat/session/{sessionId}`
Clear conversation history for a given session.

---

### FAQ Endpoints

#### `GET /api/faqs`
List all FAQs in the database.

#### `POST /api/faqs`
Create a new FAQ. Automatically triggers NLP and vector re-indexing.

* **Request Body (`Faq`)**:
  | Field | Type | Required | Description |
  | --- | --- | --- | --- |
  | `question` | String | Yes | FAQ question string |
  | `answer` | String | Yes | Detailed answer context |
  | `category` | String | No | Category tag (default `General`) |

#### `PUT /api/faqs/{id}`
Update an existing FAQ. Automatically triggers re-indexing.

#### `DELETE /api/faqs/{id}`
Delete an FAQ by ID. Automatically triggers re-indexing.

---

## Configuration

Settings are configured in `backend/src/main/resources/application.properties`:

| Property | Default Value | Description |
| --- | --- | --- |
| `server.port` | `8085` | Port the Spring Boot server listens on |
| `spring.datasource.url` | `jdbc:h2:mem:chatbotdb...` | In-memory H2 database connection string |
| `spring.h2.console.enabled` | `true` | Enable `/h2-console` interface |
| `chatbot.llm.provider` | `local` | Active default provider (`local`, `openai`, `ollama`) |
| `chatbot.llm.openai.api-key` | `""` | Default OpenAI key |
| `chatbot.llm.openai.model-name`| `gpt-4o-mini` | OpenAI LLM model selection |
| `chatbot.llm.ollama.base-url` | `http://localhost:11434`| Local Ollama API host |
| `chatbot.llm.ollama.model-name`| `llama3` | Ollama model selection |

## 👤 Author

**CodeAlpha Intern**
Java Development Internship — Task: Artificial Intelligence Chatbot
