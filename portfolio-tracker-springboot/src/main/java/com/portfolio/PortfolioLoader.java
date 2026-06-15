package com.portfolio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads a portfolio and returns the current open {@link Position}s.
 *
 * <p>Two input shapes are auto-detected (CSV or JSON):
 * <ul>
 *   <li><b>Tradebook</b> — many buy/sell rows per symbol (columns like
 *       {@code Symbol, Trade Type, Quantity, Price, ...}). These are aggregated
 *       per symbol using weighted-average cost, yielding the net quantity, the
 *       average cost of the shares still held, and the realized P&amp;L from
 *       shares already sold.</li>
 *   <li><b>Simple holdings</b> — one row per holding
 *       ({@code ticker, quantity, buy_price, buy_date}).</li>
 * </ul>
 */
final class PortfolioLoader {

    private PortfolioLoader() { }

    /** Load from a filesystem path. */
    static List<Position> load(Path path) throws IOException {
        return loadContent(path.getFileName().toString(), Files.readString(path));
    }

    /** Parse already-read content; the format is chosen from the file extension. */
    static List<Position> loadContent(String name, String content) {
        String n = name.toLowerCase();
        if (n.endsWith(".json")) return fromJson(content);
        if (n.endsWith(".csv"))  return fromCsv(Arrays.asList(content.split("\r?\n")));
        throw new IllegalArgumentException("Unsupported file (use .csv or .json): " + name);
    }

    // ---- CSV ----------------------------------------------------------------

    private static List<Position> fromCsv(List<String> lines) {
        List<String> rows = new ArrayList<>();
        for (String l : lines) if (l != null && !l.trim().isEmpty()) rows.add(l);
        if (rows.isEmpty()) throw new IllegalArgumentException("Empty portfolio file");

        String[] header = rows.get(0).split(",", -1);
        Map<String, Integer> col = new HashMap<>();
        for (int c = 0; c < header.length; c++) col.put(normKey(header[c]), c);

        boolean tradebook = col.containsKey("tradetype");
        boolean simple = col.containsKey("buyprice") || col.containsKey("ticker");

        if (tradebook) {
            List<Trade> trades = new ArrayList<>();
            for (int r = 1; r < rows.size(); r++) {
                String[] f = rows.get(r).split(",", -1);
                trades.add(new Trade(
                        cell(f, col, "symbol").toUpperCase(),
                        cell(f, col, "isin"),
                        orDefault(cell(f, col, "exchange"), "NSE"),
                        cell(f, col, "tradetype").equalsIgnoreCase("buy"),
                        parseDouble(cell(f, col, "quantity")),
                        parseDouble(cell(f, col, "price")),
                        cell(f, col, "tradedate"),
                        orDefault(cell(f, col, "orderexecutiontime"), cell(f, col, "tradedate"))));
            }
            return aggregate(trades);
        }
        if (simple) {
            List<Position> positions = new ArrayList<>();
            for (int r = 1; r < rows.size(); r++) {
                String[] f = rows.get(r).split(",", -1);
                String ticker = cell(f, col, "ticker").toUpperCase();
                positions.add(new Position(ticker, cell(f, col, "isin"),
                        toYahoo(ticker, "NSE"), "",
                        parseDouble(cell(f, col, "quantity")),
                        parseDouble(cell(f, col, "buyprice")),
                        cell(f, col, "buydate"), 0));
            }
            return positions;
        }
        throw new IllegalArgumentException(
                "Unrecognized CSV columns: " + String.join(", ", header));
    }

    // ---- JSON ---------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private static List<Position> fromJson(String text) {
        Object root = Json.parse(text);
        if (!(root instanceof List)) throw new IllegalArgumentException("Expected a JSON array");
        List<Object> arr = (List<Object>) root;
        if (arr.isEmpty()) throw new IllegalArgumentException("No rows in portfolio file");

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Object o : arr) {
            Map<String, Object> norm = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet())
                norm.put(normKey(e.getKey()), e.getValue());
            rows.add(norm);
        }

        boolean tradebook = rows.get(0).containsKey("tradetype") || rows.get(0).containsKey("type");
        if (tradebook) {
            List<Trade> trades = new ArrayList<>();
            for (Map<String, Object> m : rows) {
                String type = str(first(m, "tradetype", "type"));
                trades.add(new Trade(
                        str(first(m, "symbol", "ticker")).toUpperCase(),
                        str(first(m, "isin")),
                        orDefault(str(first(m, "exchange")), "NSE"),
                        type.equalsIgnoreCase("buy"),
                        num(first(m, "quantity", "qty")),
                        num(first(m, "price")),
                        str(first(m, "tradedate", "date")),
                        orDefault(str(first(m, "orderexecutiontime", "executedat", "tradedate", "date")),
                                  str(first(m, "tradedate", "date")))));
            }
            return aggregate(trades);
        }
        List<Position> positions = new ArrayList<>();
        for (Map<String, Object> m : rows) {
            String ticker = str(first(m, "ticker", "symbol")).toUpperCase();
            positions.add(new Position(ticker, str(first(m, "isin")),
                    toYahoo(ticker, "NSE"), "",
                    num(first(m, "quantity", "qty")),
                    num(first(m, "buyprice", "price")),
                    str(first(m, "buydate", "date")), 0));
        }
        return positions;
    }

    // ---- Aggregation (weighted-average cost) --------------------------------

    /**
     * Collapse a list of trades into one {@link Position} per symbol.
     * Trades are processed in execution order; each buy updates the
     * weighted-average cost, each sell books realized P&amp;L at the current
     * average cost (cost basis of remaining shares is unchanged).
     */
    static List<Position> aggregate(List<Trade> trades) {
        Map<String, List<Trade>> bySymbol = new LinkedHashMap<>();
        for (Trade t : trades)
            bySymbol.computeIfAbsent(t.symbol, k -> new ArrayList<>()).add(t);

        List<Position> positions = new ArrayList<>();
        for (Map.Entry<String, List<Trade>> e : bySymbol.entrySet()) {
            List<Trade> ts = e.getValue();
            ts.sort(Comparator.comparing((Trade t) -> t.executedAt));

            double qty = 0, avg = 0, realized = 0;
            String isin = "", exchange = "NSE", firstBuy = "";
            for (Trade t : ts) {
                if (!t.isin.isEmpty()) isin = t.isin;
                if (!t.exchange.isEmpty()) exchange = t.exchange;
                if (t.buy) {
                    if (firstBuy.isEmpty()) firstBuy = t.date;
                    double newQty = qty + t.quantity;
                    avg = newQty == 0 ? 0 : (qty * avg + t.quantity * t.price) / newQty;
                    qty = newQty;
                } else {
                    realized += t.quantity * (t.price - avg);
                    qty -= t.quantity;
                    if (qty <= 1e-9) { qty = Math.max(qty, 0); avg = qty == 0 ? 0 : avg; }
                }
            }
            positions.add(new Position(e.getKey(), isin, toYahoo(e.getKey(), exchange),
                    exchange, qty, avg, firstBuy, realized));
        }
        return positions;
    }

    /** Build a Yahoo Finance symbol from a bare symbol + exchange. */
    static String toYahoo(String symbol, String exchange) {
        if (symbol.contains(".")) return symbol;          // already suffixed
        String ex = exchange == null ? "" : exchange.trim().toUpperCase();
        if (ex.equals("BSE") || ex.equals("BOM")) return symbol + ".BO";
        return symbol + ".NS";                            // default to NSE
    }

    // ---- small helpers ------------------------------------------------------

    private static String normKey(String k) {
        return k == null ? "" : k.replaceAll("[\\s_]+", "").toLowerCase().trim();
    }

    private static String cell(String[] f, Map<String, Integer> col, String key) {
        Integer idx = col.get(key);
        if (idx == null || idx >= f.length || f[idx] == null) return "";
        return f[idx].trim();
    }

    private static Object first(Map<String, Object> m, String... keys) {
        for (String k : keys) if (m.get(k) != null) return m.get(k);
        return null;
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    private static double num(Object o) {
        if (o == null) return 0;
        if (o instanceof Number) return ((Number) o).doubleValue();
        return parseDouble(String.valueOf(o));
    }

    private static double parseDouble(String s) {
        if (s == null || s.trim().isEmpty()) return 0;
        return Double.parseDouble(s.trim());
    }

    private static String orDefault(String v, String fallback) {
        return v == null || v.isEmpty() ? fallback : v;
    }
}
