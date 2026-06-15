package com.portfolio;

/** A single buy/sell row from a broker tradebook. */
final class Trade {
    final String symbol;      // e.g. APARINDS
    final String isin;        // e.g. INE372A01015
    final String exchange;    // e.g. NSE
    final boolean buy;        // true = buy, false = sell
    final double quantity;
    final double price;
    final String date;        // trade date (yyyy-MM-dd)
    final String executedAt;  // order execution timestamp, used for ordering

    Trade(String symbol, String isin, String exchange, boolean buy,
          double quantity, double price, String date, String executedAt) {
        this.symbol = symbol;
        this.isin = isin;
        this.exchange = exchange;
        this.buy = buy;
        this.quantity = quantity;
        this.price = price;
        this.date = date;
        this.executedAt = executedAt;
    }
}
