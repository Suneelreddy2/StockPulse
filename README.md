# StockPulse — AI Inventory & Dynamic Pricing

StockPulse is a **reactive commerce advisor** built with **Spring Boot 3**, **React 18 (Vite + Tailwind CSS)**, and **Google Gemini**. Instead of changing prices blindly or waiting for weekly spreadsheet reviews, inventory updates and simulated sales emit asynchronous domain events that trigger AI-powered (or deterministic rule-based) **pricing** and **replenishment** recommendations requiring **human approval** before taking effect.

---

## Architecture Overview

```
Order / Stock Mutation (POST /products/{id}/orders, PATCH /products/{id}/stock)
   │
   ├─► ProductService (commits DB update + InventorySnapshot immediately)
   │      └─► Publishes InventorySignalEvent (INVENTORY_LOW / DEMAND_SPIKE)
   │
   └─► AgenticEventListener (@TransactionalEventListener AFTER_COMMIT + @Async)
          └─► RecommendationService (deduplicates PENDING per product+trigger+type)
                 └─► StrategyRegistry (runtime switchable: AI_POWERED | RULE_BASED)
                        ├─► PricingStrategy  ──► PricingSuggestion (PENDING)
                        └─► ReorderStrategy  ──► ReorderSuggestion (PENDING)
                                                      │
                                                      ▼
                                        Merchandising Console (React)
                                     [Accept -> updates price / stock]
                                     [Reject -> preserves current state]
```

### Key Architectural Highlights
- **Human-in-the-Loop Safety:** Product lifecycle follows `ACTIVE → PRICE_REVIEW_PENDING → ACTIVE` (with `OUT_OF_STOCK` at zero stock). Suggested prices and reorders are never auto-applied.
- **Pluggable Commerce Engine:** `PricingStrategy` and `ReorderStrategy` are registered in `StrategyRegistry` and switchable at runtime (`PUT /strategies/active`) without restarting the backend.
- **AI Resilience:** `LLMGateway` integrates Google Gemini (plus Groq/Ollama OpenAI-compatible support), `PromptBuilder` generates distinct prompts for `INVENTORY_LOW` (scarcity vs. clearance tradeoffs) and `DEMAND_SPIKE` (elasticity & accelerated run-rate), and `AIResponseParser` validates bounds and flags large price shifts (`>35%`) for review. Any LLM error, timeout, or malformed JSON seamlessly falls back to `RuleBasedPricingStrategy` / `RuleBasedReorderStrategy`.
- **Bonus SSE Reasoning Stream:** `POST /products/{id}/suggest-pricing/stream` streams live advisor reasoning tokens before persisting the suggestion.

---

## Tech Stack

- **Backend:** Java 17+, Spring Boot 3.3.5, Spring Data JPA, Spring Web, Spring Validation, Spring Events (`@Async` + `@TransactionalEventListener`), H2 In-Memory Database, Maven
- **Frontend:** React 18, Vite, Tailwind CSS, Axios, Recharts, Lucide Icons
- **AI:** Google Gemini API (`gemini-2.5-flash` via configurable `LLMGateway`), with deterministic Rule-Based fallback

---

## Prerequisites

- **Java JDK 17+** (Ensure `JAVA_HOME` points to a **JDK**, not a JRE)
- **Maven 3.9+**
- **Node.js 18+** and **npm**
- *(Optional)* A Google Gemini API key (`LLM_API_KEY`). **Rule-based mode and automatic AI fallback work out of the box with no API key.**

---

## Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `LLM_API_KEY` | *(empty)* | Google Gemini (or Groq) API key. Never commit keys to source control. |
| `LLM_PROVIDER` | `gemini` | LLM provider: `gemini`, `groq`, or `ollama`. |
| `LLM_MODEL` | `gemini-2.5-flash` | Model identifier for the selected provider. |
| `LLM_BASE_URL` | `https://generativelanguage.googleapis.com` | Base API URL for the LLM provider. |
| `STOCKPULSE_STRATEGY` | `AI_POWERED` | Initial active strategy (`AI_POWERED` or `RULE_BASED`). Can be changed at runtime via API/UI. |

---

### Using a `.env` File (Recommended for Local Development)

Copy `.env.example` to `.env` in the repository root and add your key (`.env` is gitignored):

```env
LLM_PROVIDER=gemini
LLM_API_KEY=your-gemini-api-key
LLM_MODEL=gemini-2.5-flash
LLM_BASE_URL=https://generativelanguage.googleapis.com
STOCKPULSE_STRATEGY=AI_POWERED
```

Spring Boot automatically loads `../.env` (and `./.env`) via `spring.config.import` in `application.properties`.

## Backend Setup (`http://localhost:8080`)

```powershell
cd backend

# Run tests
mvn test

# Start Spring Boot server
mvn spring-boot:run
```

> **Windows Note:** If `mvn` reports *"No compiler is provided in this environment"*, set `JAVA_HOME` to your JDK installation directory (for example `$env:JAVA_HOME="C:\Users\<user>\AppData\Local\Programs\Eclipse Adoptium\jdk-17.x.x-hotspot"`) before running `mvn`.

H2 Console (development): `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:stockpulse`, User: `sa`, Password: *(blank)*).

---

## Frontend Setup (`http://localhost:5173`)

```powershell
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` in your browser. The dashboard automatically polls the backend every 4 seconds to surface async recommendations.

---

## API Documentation

### Products
- `POST /products` — Create a new product (returns `201 Created`)
- `GET /products?status=&category=` — List products with optional `status` and `category` filters
- `GET /products/{id}` — Retrieve single product details
- `GET /products/{id}/price-history` — Retrieve chronological price adjustment history for a product
- `PATCH /products/{id}/stock` — Update `stockLevel` (and optional `demandVelocity`); emits async signals if below threshold or spiking
- `POST /products/{id}/orders` — Simulate a sale (`{"quantity": 1}`); returns immediately and triggers async advisor if low stock or demand spike occurs

### Pricing & Reorder Suggestions
- `POST /products/{id}/suggest-pricing` — Generate an on-demand (`MANUAL`) pricing suggestion
- `POST /products/{id}/suggest-pricing/stream` — SSE stream of AI pricing reasoning tokens + persisted suggestion
- `PATCH /pricing-suggestions/{id}` — Accept (`{"status": "ACCEPTED"}`) or Reject (`{"status": "REJECTED"}`); accepting updates `Product.currentPrice`
- `POST /products/{id}/suggest-reorder` — Generate an on-demand (`MANUAL`) reorder suggestion
- `PATCH /reorder-suggestions/{id}` — Accept or Reject; accepting increases `Product.stockLevel` by `recommendedQuantity`

### Dashboard & Strategy Settings
- `GET /suggestions/pending` — List all `PENDING` pricing and reorder suggestions
- `GET /suggestions` — List full suggestion history (`PENDING`, `ACCEPTED`, `REJECTED`)
- `GET /dashboard/stats` — KPI counts, category velocity averages, and active strategy
- `GET /inventory/alerts` — Low-stock products, out-of-stock products, demand-spike products, and recent `InventorySnapshot` events
- `GET /strategies/active` — View active strategy and LLM gateway status
- `PUT /strategies/active` — Switch strategy at runtime (`{"strategy": "RULE_BASED"}` or `{"strategy": "AI_POWERED"}`)

---

## 5-Minute Demo Workflow

1. **Inspect Seeded Data (Dashboard):**
   - Start backend and frontend. Eight products are seeded (`PRD-001` through `PRD-008`), including `PRD-003` (`Organic Cotton T-Shirt`) already in `PRICE_REVIEW_PENDING` with pending `INVENTORY_LOW` recommendations.
2. **Inventory-Low Async Trigger (`PRD-007`):**
   - Go to **Product Inventory** and click **Simulate Sale** on `PRD-007` (`Portable Charger 20K`, stock `18`, threshold `25`).
   - Order returns immediately; within ~1–4 seconds, **AI Recommendations** displays auto-generated `INVENTORY_LOW` pricing and reorder suggestions.
3. **Demand-Spike Async Trigger (`PRD-008`):**
   - On `PRD-008` (`Hoodie — Heather Grey`, stock `11`, threshold `12`, velocity `15`), set order quantity to `7` and click **Simulate Sale**.
   - Velocity jumps to `22` (> 3x Apparel peer average of `7.0`), triggering both `INVENTORY_LOW` and `DEMAND_SPIKE` suggestions with distinct badges and AI reasoning.
4. **Human Approval Checkpoint:**
   - Open **AI Recommendations**, review confidence & reasoning, and click **Accept & Publish Price** on a pricing suggestion -> verify `Product.currentPrice` updates and status returns to `ACTIVE`.
   - Click **Accept & Receive Stock** on a reorder suggestion -> verify stock increases immediately.
5. **Runtime Strategy Switching:**
   - Open **Strategy Settings**, toggle between `AI_POWERED` and `RULE_BASED`, and trigger **Price** or **Stream** on any SKU without restarting the server.

---

## Screenshots

*(Add screenshots of your running dashboard here after capturing them during demo prep)*
- `docs/screenshots/dashboard.png` — Executive Operations Dashboard & Stock vs. Threshold chart
- `docs/screenshots/inventory.png` — Product Inventory table with Simulate Sale & SSE Stream controls
- `docs/screenshots/recommendations.png` — AI Recommendations Queue with `AUTO: INVENTORY LOW` / `AUTO: DEMAND SPIKE` badges
- `docs/screenshots/strategy-settings.png` — Runtime Strategy Switcher & LLM Diagnostics
