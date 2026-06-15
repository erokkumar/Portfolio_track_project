package com.portfolio;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Fetches the latest market price for each ticker from Yahoo Finance's public
 * chart endpoint. No API key is required. A ticker that cannot be priced is
 * simply omitted from the result, so the report degrades gracefully.
 */
final class PriceFetcher {

    /** Prices keyed by ticker, plus the detected listing currency. */
    static final class Result {
        final Map<String, Double> prices;
        final String currency;
        Result(Map<String, Double> prices, String currency) {
            this.prices = prices;
            this.currency = currency;
        }
    }

    private static final String BASE = "https://query1.finance.yahoo.com/v8/finance/chart/";

    static Result fetch(List<String> tickers) {
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();

        Map<String, Double> prices = new LinkedHashMap<>();
        String currency = "INR";

        for (String ticker : new LinkedHashSet<>(tickers)) {
            try {
                String url = BASE + ticker.replace("^", "%5E") + "?interval=1d&range=1d";
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .header("User-Agent", "Mozilla/5.0 (PortfolioTracker)")
                        .timeout(Duration.ofSeconds(10))
                        .GET()
                        .build();
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
                Object[] pc = parse(resp.body());
                if (pc[0] != null) {
                    prices.put(ticker, (Double) pc[0]);
                    if (pc[1] != null) currency = (String) pc[1];
                }
            } catch (Exception ignored) {
                // leave this ticker unpriced
            }
        }
        return new Result(prices, currency);
    }

    /** Extract {@code [price, currency]} from a Yahoo chart JSON response. */
    @SuppressWarnings("unchecked")
    static Object[] parse(String body) {
        try {
            Map<String, Object> root = (Map<String, Object>) Json.parse(body);
            Map<String, Object> chart = (Map<String, Object>) root.get("chart");
            List<Object> result = (List<Object>) chart.get("result");
            if (result == null || result.isEmpty()) return new Object[]{null, null};
            Map<String, Object> meta = (Map<String, Object>) ((Map<String, Object>) result.get(0)).get("meta");
            Object price = meta.get("regularMarketPrice");
            Double p = price instanceof Number ? ((Number) price).doubleValue() : null;
            String c = meta.get("currency") != null ? String.valueOf(meta.get("currency")) : null;
            return new Object[]{p, c};
        } catch (Exception e) {
            return new Object[]{null, null};
        }
    }
}
