package com.portfolio;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for the framework-agnostic logic: weighted-average-cost
 * aggregation, report totals, graceful degradation, and number formatting.
 */
class PortfolioLogicTest {

    private static final String TRADEBOOK =
        "Symbol,ISIN,Trade Date,Exchange,Segment,Series,Trade Type,Auction,Quantity,Price,Trade ID,Order ID,Order Execution Time\n" +
        "APARINDS,INE372A01015,2023-04-10,NSE,EQ,EQ,buy,False,10,10500.00,1001,2001,2023-04-10T10:15:00\n" +
        "APARINDS,INE372A01015,2023-05-15,NSE,EQ,EQ,buy,False,5,10800.00,1002,2002,2023-05-15T11:20:00\n" +
        "APARINDS,INE372A01015,2024-01-20,NSE,EQ,EQ,sell,False,8,11500.00,1003,2003,2024-01-20T14:30:00\n" +
        "MEDANTA,INE474Q01031,2023-06-01,NSE,EQ,EQ,buy,False,50,1200.00,1004,2004,2023-06-01T09:45:00\n" +
        "MEDANTA,INE474Q01031,2024-02-10,NSE,EQ,EQ,sell,False,20,1350.00,1005,2005,2024-02-10T13:10:00\n" +
        "RELIANCE,INE002A01018,2022-01-10,NSE,EQ,EQ,buy,False,100,2400.00,1006,2006,2022-01-10T10:00:00\n" +
        "RELIANCE,INE002A01018,2023-08-15,NSE,EQ,EQ,buy,False,50,2300.00,1007,2007,2023-08-15T11:00:00\n" +
        "RELIANCE,INE002A01018,2024-03-01,NSE,EQ,EQ,sell,False,75,2950.00,1008,2008,2024-03-01T15:20:00\n";

    private Map<String, Position> positionsBySymbol() {
        Map<String, Position> m = new HashMap<>();
        for (Position p : PortfolioLoader.loadContent("sample_tradebook.csv", TRADEBOOK)) m.put(p.symbol, p);
        return m;
    }

    @Test
    void aggregatesWeightedAverageCostAndRealizedPnl() {
        Map<String, Position> m = positionsBySymbol();
        assertEquals(3, m.size());

        Position re = m.get("RELIANCE");          // 100@2400 + 50@2300, then sell 75
        assertEquals(75.0, re.quantity, 1e-6);
        assertEquals(2366.6667, re.avgCost, 1e-3);
        assertEquals(43750.0, re.realizedPnl, 1e-3);
        assertEquals("RELIANCE.NS", re.yahooTicker);

        Position ap = m.get("APARINDS");          // 10@10500 + 5@10800, then sell 8
        assertEquals(7.0, ap.quantity, 1e-6);
        assertEquals(10600.0, ap.avgCost, 1e-6);
        assertEquals(7200.0, ap.realizedPnl, 1e-6);
    }

    @Test
    void csvAndJsonProduceTheSamePositions() {
        String json =
            "[{\"symbol\":\"RELIANCE\",\"isin\":\"INE002A01018\",\"exchange\":\"NSE\",\"trade_type\":\"buy\",\"quantity\":100,\"price\":2400,\"order_execution_time\":\"2022-01-10T10:00:00\"}," +
            "{\"symbol\":\"RELIANCE\",\"exchange\":\"NSE\",\"trade_type\":\"buy\",\"quantity\":50,\"price\":2300,\"order_execution_time\":\"2023-08-15T11:00:00\"}," +
            "{\"symbol\":\"RELIANCE\",\"exchange\":\"NSE\",\"trade_type\":\"sell\",\"quantity\":75,\"price\":2950,\"order_execution_time\":\"2024-03-01T15:20:00\"}]";
        List<Position> fromJson = PortfolioLoader.loadContent("p.json", json);
        assertEquals(1, fromJson.size());
        assertEquals(75.0, fromJson.get(0).quantity, 1e-6);
        assertEquals(2366.6667, fromJson.get(0).avgCost, 1e-3);
        assertEquals(43750.0, fromJson.get(0).realizedPnl, 1e-3);
    }

    @Test
    void computesReportTotalsWithMockPrices() {
        List<Position> positions = PortfolioLoader.loadContent("sample_tradebook.csv", TRADEBOOK);
        Map<String, Double> prices = new LinkedHashMap<>();
        prices.put("APARINDS.NS", 11000.0);
        prices.put("MEDANTA.NS", 1300.0);
        prices.put("RELIANCE.NS", 2900.0);

        ReportBuilder.Report rep =
            ReportBuilder.build(positions, new PriceFetcher.Result(prices, "INR"), "sample_tradebook.csv");

        assertEquals(287700.0, rep.summary.totalInvested, 1e-3);
        assertEquals(333500.0, rep.summary.totalCurrent, 1e-3);
        assertEquals(45800.0, rep.summary.totalUnrealized, 1e-3);
        assertEquals(53950.0, rep.summary.totalRealized, 1e-3);

        double alloc = 0;
        for (ReportBuilder.Row r : rep.rows) if (r.priced) alloc += r.allocationPct;
        assertEquals(100.0, alloc, 1e-6);
    }

    @Test
    void degradesGracefullyWhenPricesMissing() {
        List<Position> positions = PortfolioLoader.loadContent("sample_tradebook.csv", TRADEBOOK);
        ReportBuilder.Report rep =
            ReportBuilder.build(positions, new PriceFetcher.Result(new HashMap<>(), "INR"), "x.csv");

        assertEquals(0, rep.summary.pricedCount);
        assertEquals(3, rep.summary.holdingsCount);
        assertEquals(53950.0, rep.summary.totalRealized, 1e-3);   // realized still computed
    }

    @Test
    void formatsIndianGrouping() {
        assertEquals("1,77,500.00", Format.indian(177500, 2));
        assertEquals("2,366.67", Format.indian(2366.6667, 2));
    }
}
