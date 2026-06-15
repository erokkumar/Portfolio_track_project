package com.portfolio;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Web endpoints:
 * <ul>
 *   <li>{@code GET /} — the HTML dashboard (rendered fresh on each request).</li>
 *   <li>{@code GET /api/summary} — the portfolio totals as JSON.</li>
 * </ul>
 */
@RestController
public class PortfolioController {

    private final PortfolioService service;

    public PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    public String dashboard() {
        return HtmlRenderer.render(service.buildReport());
    }

    @GetMapping(value = "/api/summary", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> summary() {
        ReportBuilder.Summary s = service.buildReport().summary;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalInvested", s.totalInvested);
        out.put("totalCurrent", s.totalCurrent);
        out.put("totalUnrealized", s.totalUnrealized);
        out.put("totalUnrealizedPct", s.totalUnrealizedPct);
        out.put("totalRealized", s.totalRealized);
        out.put("holdingsCount", s.holdingsCount);
        out.put("pricedCount", s.pricedCount);
        out.put("generatedAt", s.generatedAt);
        return out;
    }
}
