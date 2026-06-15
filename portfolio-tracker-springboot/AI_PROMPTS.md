# AI Assistance — Prompts Used

Per the project guidelines, this records where an AI assistant (Claude) was used
and the prompts that drove it. Design decisions (Spring Boot structure, keeping
the core framework-agnostic, weighted-average cost for the tradebook) and the
final review were mine.

## 1. Spring Boot scaffold

> Build a small **Spring Boot** app (Maven, Java 17, `spring-boot-starter-web`)
> that reads a broker tradebook (CSV/JSON), fetches live prices from Yahoo
> Finance, and serves a web dashboard. Keep the market-data and computation
> logic in plain framework-agnostic classes; expose it through a thin
> `@Service` + `@RestController`.

## 2. Tradebook aggregation

> The tradebook has multiple buys and sells per symbol. Aggregate per symbol
> using **weighted-average cost**: maintain net quantity and average cost; on a
> buy update the average, on a sell book realized P&L at the current average and
> reduce the quantity. Process trades in execution-time order.

## 3. Prices & symbol mapping

> Fetch each symbol's latest price from Yahoo Finance's public chart endpoint
> with `HttpClient`, no API key. Map `Symbol` + `Exchange` to a Yahoo ticker
> (`NSE → .NS`, `BSE → .BO`). Skip a symbol gracefully if it can't be priced.

## 4. Web layer & config

> `GET /` returns the HTML dashboard (cards, allocation doughnut via Chart.js,
> colour-coded P&L table); `GET /api/summary` returns the totals as JSON. Make
> the portfolio file configurable via `portfolio.file`, resolved from the
> filesystem first then the classpath so the bundled sample works out of the box.

## 5. Tests

> Add JUnit 5 tests for the weighted-average-cost math against the sample
> tradebook (e.g. RELIANCE → 75 @ 2366.67, realized 43,750; totals invested
> 2,87,700 / realized 53,950) and for graceful handling of missing prices.

---

**Tooling:** Claude (Anthropic). The framework-agnostic core was compiled and
run against the sample tradebook to verify the weighted-average-cost math, JSON
parsing, currency formatting, and graceful handling of unavailable prices before
committing.
