# Architecture Decision Record (ADR) — StockPulse

> **Project:** StockPulse – AI Inventory & Dynamic Pricing  
> **Scope:** Reactive Commerce Advisor (Sprint 1 Hackathon Foundation)  
> **Format:** Context → Options → Decision → Tradeoffs  

---

## ADR-001: Commerce Logic Placement & Boundary Separation

### Context
StockPulse manages catalog inventory mutations, asynchronous signal detection, pricing/reorder intelligence, and human approval workflows. Without clear boundaries, a single `ProductService` quickly turns into a god class coupling JPA persistence, order simulation, LLM prompts, and approval state machines.

### Options
1. **Fat Service Layer (`ProductService` owns everything):** Put pricing formulas, reorder math, LLM calls, and stock mutations inside one service class.
2. **Pure Anemic Domain + Separate Service & Strategy Layers (Chosen Hybrid):** Keep entity state invariants (`Product.updateStock`, `Product.applyApprovedPrice`, `Product.markPriceReviewPending`, `Product.resolvePriceReview`) inside the `Product` entity; isolate inventory mutations in `ProductService`; isolate suggestion lifecycle & approvals in `RecommendationService`; and encapsulate pricing/replenishment decision algorithms inside pluggable `PricingStrategy` and `ReorderStrategy` beans.

### Decision
We placed **state transition invariants** on `Product`, **inventory/order orchestration** in `ProductService`, **suggestion lifecycle & approval persistence** in `RecommendationService`, **category peer benchmarking** in `CategoryMetricsService`, and **commerce decision rules/AI calls** behind `PricingStrategy` and `ReorderStrategy`.

### Tradeoffs
- **Gained:** Controllers stay thin; HTTP manual endpoints (`/products/{id}/suggest-pricing`) and async event handlers (`AgenticEventListener`) invoke the exact same `RecommendationService` and strategy contracts; unit-testing rules and parsers requires zero database setup.
- **Cost:** More files and DTO boundaries (`AdvisorContext`, `PricingDecision`, `ReorderDecision`) compared to writing logic directly inside `ProductService`.

---

## ADR-002: Unified vs. Separate Pricing and Reorder Contracts

### Context
When inventory drops or demand spikes, StockPulse must recommend **both** a price adjustment (`PricingSuggestion`) and a replenishment quantity (`ReorderSuggestion`). An AI-powered implementation could either make one combined LLM call returning both fields or two independent calls behind separate strategy interfaces.

### Options
1. **Unified `CommerceAdvisor` Interface + Single Combined LLM Call:** One prompt returns `{ recommendedPrice, direction, recommendedQuantity, ... }` in a single round trip.
2. **Split Contracts (`PricingStrategy` & `ReorderStrategy`) with Independent LLM Calls (Chosen):** Separate strategy interfaces, separate domain-tuned prompts in `PromptBuilder`, and independent parsing/fallback in `AIPricingStrategy` and `AIReorderStrategy`.

### Decision
We chose **separate `PricingStrategy` and `ReorderStrategy` contracts** (and independent LLM calls).

### Tradeoffs
- **Gained:**
  - **Independent Fallback Granularity:** If the LLM returns a valid reorder quantity but a hallucinated negative price, only `AIPricingStrategy` falls back to `RuleBasedPricingStrategy` while keeping the valid AI reorder recommendation.
  - **Focused Prompt Quality:** Pricing decisions weigh scarcity vs. clearance tradeoffs and elasticity, whereas reorder decisions weigh lead times, days of cover, and safety buffers. Separate JSON schemas reduce malformed outputs.
  - **Sprint 2 Plug-in Flexibility:** A `CompetitorAwarePricingStrategy` can be added to `PricingStrategy` without forcing it to implement reorder logic.
- **Cost:** Two HTTP requests to Gemini per trigger instead of one (higher latency and token usage on the async background thread, though mitigated because order endpoints return immediately without waiting for AI).

---

## ADR-003: Runtime Strategy Switching Without Restart

### Context
Merchandisers and demo operators must switch between `RULE_BASED` and `AI_POWERED` strategies at runtime without restarting Spring Boot, and both HTTP endpoints and async event handlers must immediately observe the change.

### Options
1. **Spring `@Profile` / `@ConditionalOnProperty`:** Select bean at startup via configuration. Requires application restart to switch.
2. **Bean Map Registry with `AtomicReference<StrategyMode>` (Chosen):** `StrategyRegistry` auto-discovers all `PricingStrategy` and `ReorderStrategy` Spring beans into `EnumMap<StrategyMode, ...>` and tracks the active mode in a thread-safe `AtomicReference<StrategyMode>`, exposed via `GET/PUT/PATCH /strategies/active`.

### Decision
We implemented `StrategyRegistry` backed by Spring dependency injection of `List<PricingStrategy>` and `List<ReorderStrategy>`, initialized from `stockpulse.strategy.active` and mutable at runtime via `StrategyController`.

### Tradeoffs
- **Gained:** Zero-downtime switching; thread-safe visibility across Tomcat HTTP threads and `stockPulseExecutor` async threads; Sprint 2 strategies (e.g., `COMPETITOR_AWARE`) automatically register simply by implementing `PricingStrategy` as a `@Component`.
- **Cost:** Strategy state is in-memory per instance (in a multi-instance Sprint 3 deployment, this flag would move to Redis or a database config table).

---

## ADR-004: LLM Failure Handling, Bounds Guardrails & Rule-Based Fallback

### Context
External LLM APIs (Gemini, Groq, Ollama) can fail due to missing API keys, 429 rate limits, network timeouts, markdown-wrapped/malformed JSON, or hallucinated absurd outputs (e.g., `$0.00` or `$999,999`). In an automated loop, silent drops are unacceptable.

### Options
1. **Fail Fast / Propagate HTTP 500:** Surface LLM errors to callers and drop async recommendations.
2. **Layered Validation + Deterministic Rule-Based Fallback (Chosen):**
   - `LLMGateway` enforces 15s connect/read timeouts and wraps provider/auth/HTTP errors in `LLMIntegrationException`.
   - `AIResponseParser` strips markdown code fences, validates positive price, rejects extreme hallucinations (`< 0.2x` or `> 5.0x` current price), flags shifts `> 35%` (`flaggedForReview = true`), validates positive integer reorder quantity, and enforces `0.0 <= confidence <= 1.0`.
   - `AIPricingStrategy` / `AIReorderStrategy` catch any failure and immediately delegate to `RuleBasedPricingStrategy` / `RuleBasedReorderStrategy`, tagging `strategyUsed = "AI_POWERED (Fallback: RULE_BASED)"`.
   - `RecommendationService` wraps execution in an outer safety fallback so async recommendations are never silently dropped.

### Decision
We chose **strict parser guardrails + automatic deterministic fallback** with explicit provenance in `strategyUsed` and `reasoning`.

### Tradeoffs
- **Gained:** 100% uptime for merchandising recommendations even with no `LLM_API_KEY` configured or during Gemini outages; full audit transparency when fallback occurs.
- **Cost:** Slightly more boilerplate in `AIResponseParser` and dual strategy injection; flagged extreme prices still require human scrutiny before approval.

---

## ADR-005: Event-Driven Asynchronous Recommendation Loop & Peer Velocity Baseline

### Context
When `POST /products/{id}/orders` or `PATCH /products/{id}/stock` updates inventory, order latency must remain sub-50ms and never block on LLM network calls. At the same time, triggers must only fire on genuine inventory/velocity changes (not a cron timer).

### Options
1. **Inline Synchronous AI Calls:** Run AI inside `POST /products/{id}/orders` before returning HTTP 200.
2. **Scheduled Polling (`@Scheduled`):** Periodically scan all products for low stock.
3. **Spring `ApplicationEventPublisher` + `@TransactionalEventListener(AFTER_COMMIT)` + `@Async` (Chosen):** `ProductService` commits the stock/order update immediately, publishes `InventorySignalEvent`, and `AgenticEventListener` processes it asynchronously on `stockPulseExecutor` after the DB transaction commits.

### Decision
We chose **transactional after-commit async events** (`@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)` + `@Async("stockPulseExecutor")`).

In addition, `CategoryMetricsService` computes **category peer average demand velocity** (excluding the target SKU when peers exist in the category) for the `3x` demand-spike threshold. Mathematically, in categories with `<= 3` SKUs, including the spiking SKU in its own mean makes `velocity > 3 * inclusiveMean` impossible; comparing against category peers prevents self-dampening and accurately detects viral anomalies.

### Tradeoffs
- **Gained:** Order API returns immediately without waiting for AI; `AFTER_COMMIT` prevents async threads from reading uncommitted stock levels; matches real event-driven reactive architecture.
- **Cost:** UI relies on short-interval polling (4s) or manual refresh to surface newly arrived async suggestions (upgradable to WebSockets/SSE push in Sprint 2).

---

## ADR-006: Idempotency & Duplicate Prevention

### Context
A viral product like `PRD-008` may receive 10 rapid orders while stock is already below `reorderThreshold`, or fire both `INVENTORY_LOW` and `DEMAND_SPIKE` simultaneously. Generating duplicate `PENDING` suggestions floods the merchandiser queue and wastes LLM calls.

### Options
1. **Allow Multiple Pending Suggestions:** Create a new suggestion on every order.
2. **Composite Pending Check + Per-Key Synchronization (Chosen):** Before calling the strategy and saving, `RecommendationService` acquires a per-key lock (`productId + ":" + triggerReason + ":" + type`) and checks `existsByProductIdAndTriggerReasonAndStatus(productId, triggerReason, PENDING)`.

### Decision
We enforce **strict uniqueness per `(productId, triggerReason, suggestionType)` while `status == PENDING`**, while permitting `INVENTORY_LOW` and `DEMAND_SPIKE` to coexist independently for the same product because they represent distinct business signals.

### Tradeoffs
- **Gained:** Zero duplicate pending alerts on burst orders; preserves both `INVENTORY_LOW` and `DEMAND_SPIKE` perspectives when a product simultaneously runs low and spikes.
- **Cost:** In-memory `ConcurrentHashMap` locks work for a single backend node; multi-node horizontal scaling would require a database unique partial index or distributed lock.

---

## ADR-007: Mandatory Human Approval Checkpoint

### Context
Dynamic pricing errors or premature supplier orders directly impact revenue, brand trust, and working capital.

### Decision
StockPulse **never** mutates `Product.currentPrice` or `Product.stockLevel` automatically when a recommendation is generated. Instead:
- New pricing suggestions transition the product to `PRICE_REVIEW_PENDING` (`ACTIVE -> PRICE_REVIEW_PENDING -> ACTIVE`).
- Only explicit human action (`PATCH /pricing-suggestions/{id}` or `PATCH /reorder-suggestions/{id}` with `ACCEPTED` / `REJECTED`, validated from `PENDING`) applies the price change or simulates inbound replenishment stock.
- Accepting or rejecting validates current state (`409 Conflict` if already decided) and cleanly resolves `Product.status`.

### Tradeoffs
- **Gained:** Eliminates runaway automated price hikes/drops and hallucinated POs; builds merchandiser trust through plain-English AI reasoning and confidence scores.
- **Cost:** Introduces human review latency between signal detection and live catalog price updates (addressed in Sprint 3 via optional confidence-bounded guardrails).

---

## ADR-008: Sprint 2 Extensibility & Deliberate Exclusions

### Extensibility Seams in Code
1. **Margin Floors:** `Product` already includes nullable `costPrice` (`backend/.../entity/Product.java`) so Sprint 2 can enforce `recommendedPrice >= costPrice * (1 + minMargin)` inside `AIResponseParser` and `PricingStrategy` without schema migration breakage.
2. **Supplier Catalogs:** `Product` includes nullable `supplierId` so Sprint 2 `ReorderSuggestion` execution can dispatch automated POs to the assigned supplier.
3. **Competitor-Aware Pricing:** Adding `CompetitorAwarePricingStrategy implements PricingStrategy` and a `COMPETITOR_AWARE` value to `StrategyMode` automatically plugs into `StrategyRegistry` with zero changes to controllers or `AgenticEventListener`.

### Deliberate Exclusions (Sprint 1 Priorities)
- **Authentication / RBAC:** Excluded to focus engineering time on the event-driven commerce engine and AI guardrails; Spring Security can wrap controllers in Sprint 2.
- **Automated Purchase Order Dispatch & Competitor Scraping:** Out of scope for Sprint 1; modeled via `supplierId` and pluggable `PricingStrategy` seams.
- **Customer Storefront, Cart & Payment Processing:** StockPulse is an internal merchandising advisor, not an e-commerce storefront; `POST /products/{id}/orders` models the inbound order event stream directly.
- **Distributed Message Broker (Kafka/RabbitMQ):** Spring `ApplicationEventPublisher` + `@Async` provides clean in-process decoupling with zero external broker setup overhead for a 5-hour sprint, and `InventorySignalEvent` can be forwarded to Kafka in Sprint 2 without altering domain services.

---

## ADR-009: Frontend Stack Selection (React 18 + Vite vs. Angular 17)

### Context
StockPulse requires a responsive merchandising console supporting live polling, toast feedback, SSE reasoning streaming, and rapid UI iteration within a 5-hour solo hackathon window.

### Options
1. **Angular 17:** Full-featured framework with built-in RxJS, HttpClient, and opinionated module/standalone structure, at the cost of higher boilerplate for forms, modals, and chart integration.
2. **React 18 + Vite + Tailwind CSS + Axios + Recharts (Chosen):** Lightweight component model, fast Vite HMR builds, direct `fetch` `ReadableStream` handling for SSE, and rapid utility-first styling.

### Decision
We chose **React 18 with Vite, Tailwind CSS, Axios, and Recharts** for the merchandising console (`frontend/`).

### Tradeoffs
- **Gained:** Minimal boilerplate for the approval queue, order simulator, and SSE modal; sub-second dev rebuilds; clean separation of API calls (`services/api.js`) and polling (`hooks/usePolling.js`).
- **Cost:** Less built-in structural enforcement than Angular (mitigated by organizing strictly into `services/`, `hooks/`, `components/`, and `pages/`).
