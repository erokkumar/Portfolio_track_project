package com.portfolio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrates the report: locate the portfolio file (filesystem first, then
 * classpath), aggregate the trades into positions, fetch live prices, and
 * compute the metrics. The portfolio location is configurable via the
 * {@code portfolio.file} property (or {@code --portfolio.file=...} at startup).
 */
@Service
public class PortfolioService {

    private final String portfolioFile;

    public PortfolioService(@Value("${portfolio.file:sample_tradebook.csv}") String portfolioFile) {
        this.portfolioFile = portfolioFile;
    }

    public ReportBuilder.Report buildReport() {
        String content = readPortfolio(portfolioFile);
        List<Position> positions = PortfolioLoader.loadContent(portfolioFile, content);
        PriceFetcher.Result prices = PriceFetcher.fetch(tickers(positions));
        return ReportBuilder.build(positions, prices, baseName(portfolioFile));
    }

    /** Read the portfolio from disk if the path exists, otherwise from the classpath. */
    private String readPortfolio(String location) {
        try {
            Path p = Path.of(location);
            if (Files.exists(p)) return Files.readString(p);
        } catch (Exception ignored) {
            // not a filesystem path — fall through to the classpath
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(location)) {
            if (in == null) {
                throw new IllegalArgumentException("Portfolio file not found on disk or classpath: " + location);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read portfolio: " + location, e);
        }
    }

    private static List<String> tickers(List<Position> positions) {
        List<String> t = new ArrayList<>();
        for (Position p : positions) if (p.quantity > 1e-9) t.add(p.yahooTicker);
        return t;
    }

    private static String baseName(String location) {
        String s = location.replace('\\', '/');
        int slash = s.lastIndexOf('/');
        return slash >= 0 ? s.substring(slash + 1) : s;
    }
}
