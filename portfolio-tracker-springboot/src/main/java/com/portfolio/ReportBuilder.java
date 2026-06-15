package com.portfolio;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Combines aggregated {@link Position}s with live prices into per-row metrics
 * and a portfolio-level summary (unrealized + realized P&amp;L, allocation).
 */
final class ReportBuilder {

    static final class Row {
        final Position p;
        final Double currentPrice;   // null if unavailable
        final double invested;       // quantity * avgCost
        final Double currentValue;   // null if unpriced
        final Double unrealizedAbs;
        final Double unrealizedPct;
        Double allocationPct;        // filled in a second pass
        final boolean priced;
        Row(Position p, Double currentPrice, double invested, Double currentValue,
            Double unrealizedAbs, Double unrealizedPct, boolean priced) {
            this.p = p;
            this.currentPrice = currentPrice;
            this.invested = invested;
            this.currentValue = currentValue;
            this.unrealizedAbs = unrealizedAbs;
            this.unrealizedPct = unrealizedPct;
            this.priced = priced;
        }
    }

    static final class Summary {
        double totalInvested, totalCurrent, totalUnrealized, totalUnrealizedPct, totalRealized;
        int holdingsCount, pricedCount;
        String generatedAt;
    }

    static final class Report {
        List<Row> rows;
        Summary summary;
        String currency;
        String symbol;
        String sourceFile;
    }

    static Report build(List<Position> positions, PriceFetcher.Result pr, String sourceFile) {
        List<Row> rows = new ArrayList<>();
        double totalCurrent = 0, totalRealized = 0;

        for (Position p : positions) {
            totalRealized += p.realizedPnl;
            if (p.quantity <= 1e-9) continue;            // fully closed: realized only

            Double price = pr.prices.get(p.yahooTicker);
            double invested = p.quantity * p.avgCost;
            if (price == null) {
                rows.add(new Row(p, null, invested, null, null, null, false));
                continue;
            }
            double cv = p.quantity * price;
            double unreal = cv - invested;
            totalCurrent += cv;
            rows.add(new Row(p, price, invested, cv, unreal,
                    invested != 0 ? unreal / invested * 100 : 0.0, true));
        }

        for (Row r : rows)
            if (r.priced && totalCurrent != 0)
                r.allocationPct = r.currentValue / totalCurrent * 100;

        double totalInvested = 0;
        int priced = 0;
        for (Row r : rows) if (r.priced) { totalInvested += r.invested; priced++; }
        double totalUnreal = totalCurrent - totalInvested;

        Summary s = new Summary();
        s.totalInvested = totalInvested;
        s.totalCurrent = totalCurrent;
        s.totalUnrealized = totalUnreal;
        s.totalUnrealizedPct = totalInvested != 0 ? totalUnreal / totalInvested * 100 : 0.0;
        s.totalRealized = totalRealized;
        s.holdingsCount = rows.size();
        s.pricedCount = priced;
        s.generatedAt = new SimpleDateFormat("dd MMM yyyy, hh:mm a").format(new Date());

        Report rep = new Report();
        rep.rows = rows;
        rep.summary = s;
        rep.currency = pr.currency;
        rep.symbol = Format.currencySymbol(pr.currency);
        rep.sourceFile = sourceFile;
        return rep;
    }
}
