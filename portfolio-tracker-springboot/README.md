# 📈 Portfolio Tracker (Spring Boot)

A small, focused **Spring Boot** application that turns a broker **tradebook**
(the CSV/JSON your broker exports) into a live portfolio dashboard. It aggregates
your trades into current holdings, fetches live market prices, and shows current
value, P&L, and allocation on a clean web page.

Built for NSE/Indian equities (Yahoo Finance `.NS` symbols).

## Why it's more than a CSV reader

A real tradebook has **multiple buys *and* sells per symbol**. This app:

- aggregates trades per symbol using **weighted-average cost (WAC)**,
- tracks **net quantity** held and its **average cost**,
- books **realized P&L** from shares already sold, and
- computes **unrealized P&L** on shares still held.

So `RELIANCE` with buys of 100 + 50 and a sell of 75 correctly becomes
**75 shares @ ₹2,366.67 avg**, with **₹43,750 realized** — not "150 shares".

## Tech stack

- **Spring Boot 3** (`spring-boot-starter-web`, embedded Tomcat), **Java 17**.
- The market-data and computation logic is **plain JDK** (no extra libraries):
  `HttpClient` for Yahoo prices, a tiny hand-written JSON parser, and a
  framework-agnostic core that is unit-tested with JUnit 5.

## Requirements

- **Java 17+** and **Maven 3.8+** (`java -version`, `mvn -version`).

## Run

```bash
mvn spring-boot:run
# then open http://localhost:8080
```

Point it at your own tradebook (filesystem path or classpath resource):

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--portfolio.file=/path/to/tradebook.csv
```

Build a runnable jar instead:

```bash
mvn clean package
java -jar target/portfolio-tracker-0.1.0.jar --portfolio.file=/path/to/tradebook.csv
```

## Endpoints

| Method & path     | Description                                  |
|-------------------|----------------------------------------------|
| `GET /`           | HTML dashboard (cards, allocation chart, table) |
| `GET /api/summary`| Portfolio totals as JSON                      |

## Project structure

```
portfolio-tracker/
├── pom.xml
├── src/main/java/com/portfolio/
│   ├── PortfolioTrackerApplication.java   # @SpringBootApplication entry point
│   ├── PortfolioController.java           # @RestController  (/, /api/summary)
│   ├── PortfolioService.java              # @Service  (orchestration + config)
│   ├── PortfolioLoader.java               # parse CSV/JSON + aggregate (WAC)
│   ├── PriceFetcher.java                  # Yahoo Finance chart API via HttpClient
│   ├── ReportBuilder.java                 # invested / current / P&L / allocation
│   ├── HtmlRenderer.java                  # the dashboard HTML
│   ├── Format.java                        # Indian (lakh/crore) number formatting
│   ├── Json.java                          # tiny dependency-free JSON parser
│   ├── Trade.java / Position.java         # data types
├── src/main/resources/
│   ├── application.properties             # server.port=8080, portfolio.file=...
│   ├── sample_tradebook.csv               # bundled sample (the provided data)
│   └── sample_tradebook.json
└── src/test/java/com/portfolio/
    └── PortfolioLogicTest.java            # JUnit 5 tests for the WAC math
```

## Architecture

The web layer is thin: `PortfolioController` calls `PortfolioService`, which
locates the portfolio file (filesystem first, then classpath), runs the
framework-agnostic core (`PortfolioLoader` → `PriceFetcher` → `ReportBuilder`),
and hands the result to `HtmlRenderer`. Keeping the core free of Spring makes it
trivial to unit-test and reuse.

## Input formats

**Tradebook** (auto-detected by a `Trade Type` column) — CSV:

```csv
Symbol,ISIN,Trade Date,Exchange,Segment,Series,Trade Type,Auction,Quantity,Price,Trade ID,Order ID,Order Execution Time
RELIANCE,INE002A01018,2022-01-10,NSE,EQ,EQ,buy,False,100,2400.00,1006,2006,2022-01-10T10:00:00
RELIANCE,INE002A01018,2024-03-01,NSE,EQ,EQ,sell,False,75,2950.00,1008,2008,2024-03-01T15:20:00
```

A **simple holdings** format (`ticker,quantity,buy_price,buy_date`) is also
accepted. Both work as JSON arrays. Symbols are mapped to Yahoo tickers from the
`Exchange` column (`NSE → .NS`, `BSE → .BO`); already-suffixed symbols are kept.

## How it works

1. **Load & aggregate** (`PortfolioLoader`) — group trades per symbol, sort by
   execution time, fold with weighted-average cost: each *buy* updates the
   average; each *sell* books `qty × (sell − avg)` realized and reduces quantity.
2. **Fetch prices** (`PriceFetcher`) — one call per symbol to Yahoo Finance's
   public chart endpoint; missing prices are tolerated.
3. **Compute** (`ReportBuilder`) — `invested = qty × avg`, `current = qty × price`,
   `unrealized = current − invested`, and `allocation %` of total current value.
4. **Render** (`HtmlRenderer`) — dashboard refetched on each request.

## Worked example (the bundled sample)

| Symbol   | Net qty | Avg cost   | Invested        | Realized   |
|----------|--------:|-----------:|----------------:|-----------:|
| APARINDS |       7 | ₹10,600.00 |     ₹74,200.00  |  ₹7,200.00 |
| MEDANTA  |      30 |  ₹1,200.00 |     ₹36,000.00  |  ₹3,000.00 |
| RELIANCE |      75 |  ₹2,366.67 |  ₹1,77,500.00   | ₹43,750.00 |
| **Total**|         |            | **₹2,87,700.00**| **₹53,950.00** |

(Current value, unrealized P&L and allocation depend on live prices at run time.)

## Tests

```bash
mvn test
```

`PortfolioLogicTest` verifies the weighted-average-cost aggregation, the report
totals against the sample, CSV/JSON parity, graceful handling of missing prices,
and Indian number formatting.

## Notes & limitations

- Yahoo Finance is an unofficial, free source; it can occasionally rate-limit.
  The app degrades gracefully when a price is unavailable.
- WAC is used for cost basis (broker-typical); FIFO could be swapped into
  `PortfolioLoader.aggregate`.
- Prices are shown in the symbol's listing currency (INR for `.NS`).
- Demonstration project — **not investment advice**.
