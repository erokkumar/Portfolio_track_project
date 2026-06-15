package com.portfolio;

/**
 * A net open position in one symbol, aggregated from the tradebook using
 * weighted-average cost. {@code quantity == 0} means the position was fully
 * closed (only {@code realizedPnl} remains meaningful).
 */
final class Position {
    final String symbol;       // e.g. APARINDS
    final String isin;         // e.g. INE372A01015
    final String yahooTicker;  // e.g. APARINDS.NS
    final String exchange;     // e.g. NSE
    final double quantity;     // net shares still held
    final double avgCost;      // weighted-average buy price of the held shares
    final String firstBuyDate; // earliest buy date (for reference)
    final double realizedPnl;  // booked P&L from shares already sold

    Position(String symbol, String isin, String yahooTicker, String exchange,
             double quantity, double avgCost, String firstBuyDate, double realizedPnl) {
        this.symbol = symbol;
        this.isin = isin;
        this.yahooTicker = yahooTicker;
        this.exchange = exchange;
        this.quantity = quantity;
        this.avgCost = avgCost;
        this.firstBuyDate = firstBuyDate;
        this.realizedPnl = realizedPnl;
    }
}
