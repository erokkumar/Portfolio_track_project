package com.portfolio;

/** Renders the portfolio report as a single, self-contained HTML dashboard. */
final class HtmlRenderer {

    static String render(ReportBuilder.Report rep) {
        String cur = rep.currency;
        String sym = rep.symbol;
        ReportBuilder.Summary s = rep.summary;
        String pnlCls = s.totalUnrealized >= 0 ? "pos" : "neg";
        String realCls = s.totalRealized >= 0 ? "pos" : "neg";

        StringBuilder b = new StringBuilder(16000);
        b.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n")
         .append("<meta charset=\"UTF-8\"/>\n")
         .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\"/>\n")
         .append("<title>Portfolio Tracker</title>\n")
         .append("<script src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.1/dist/chart.umd.min.js\"></script>\n")
         .append("<style>\n").append(CSS).append("\n</style>\n</head>\n<body>\n")
         .append("<div class=\"wrap\">\n");

        // Header
        b.append("<header class=\"page\"><div>")
         .append("<h1>Portfolio Tracker</h1>")
         .append("<div class=\"sub\">Source: <strong>").append(esc(rep.sourceFile)).append("</strong>")
         .append(" &nbsp;·&nbsp; Updated ").append(esc(s.generatedAt))
         .append(" &nbsp;·&nbsp; Prices in <strong>").append(esc(cur)).append("</strong></div></div>")
         .append("<span class=\"pill\">").append(s.pricedCount).append('/').append(s.holdingsCount)
         .append(" holdings priced</span></header>\n");

        // Summary cards
        b.append("<section class=\"cards\">")
         .append(card("Invested", Format.money(s.totalInvested, cur, sym), null, null))
         .append(card("Current Value", Format.money(s.totalCurrent, cur, sym), null, null))
         .append(card("Unrealized P&amp;L", Format.signedMoney(s.totalUnrealized, cur, sym),
                 Format.signedPct(s.totalUnrealizedPct, cur), pnlCls))
         .append(card("Realized P&amp;L", Format.signedMoney(s.totalRealized, cur, sym),
                 "booked from sells", realCls))
         .append("</section>\n");

        // Allocation chart + holdings table
        b.append("<section class=\"grid2\">")
         .append("<div class=\"card\"><h2>Allocation by value</h2>")
         .append("<div class=\"chart-box\"><canvas id=\"allocChart\"></canvas></div></div>")
         .append("<div class=\"card table-card\"><h2>Holdings</h2><table><thead><tr>")
         .append("<th>Symbol</th><th>Qty</th><th>Avg Cost</th><th>LTP</th>")
         .append("<th>Invested</th><th>Current</th><th>Unrl P&amp;L</th><th>Unrl %</th>")
         .append("<th>Realized</th><th>Alloc %</th></tr></thead><tbody>");

        for (ReportBuilder.Row r : rep.rows) {
            Position p = r.p;
            b.append("<tr><td class=\"tkr\">").append(esc(p.symbol));
            if (!p.isin.isEmpty()) b.append("<div class=\"isin\">").append(esc(p.isin)).append("</div>");
            b.append("</td>");
            b.append("<td>").append(Format.num(p.quantity, cur, 0)).append("</td>");
            b.append("<td>").append(Format.money(p.avgCost, cur, sym)).append("</td>");
            if (r.priced) {
                String pc = r.unrealizedAbs >= 0 ? "pos" : "neg";
                double aw = (r.allocationPct == null ? 0 : r.allocationPct) * 0.6;
                b.append("<td>").append(Format.money(r.currentPrice, cur, sym)).append("</td>")
                 .append("<td>").append(Format.money(r.invested, cur, sym)).append("</td>")
                 .append("<td>").append(Format.money(r.currentValue, cur, sym)).append("</td>")
                 .append("<td><span class=\"chip ").append(pc).append("\">")
                 .append(Format.signedMoney(r.unrealizedAbs, cur, sym)).append("</span></td>")
                 .append("<td class=\"").append(pc).append("\">")
                 .append(Format.signedPct(r.unrealizedPct, cur)).append("</td>")
                 .append("<td class=\"").append(p.realizedPnl >= 0 ? "pos" : "neg").append("\">")
                 .append(Format.signedMoney(p.realizedPnl, cur, sym)).append("</td>")
                 .append("<td>").append(Format.num(r.allocationPct, cur, 1))
                 .append("%<span class=\"alloc-bar\" style=\"width:")
                 .append(String.format("%.1f", aw)).append("px\"></span></td>");
            } else {
                b.append("<td colspan=\"4\" class=\"muted\" style=\"text-align:center\">price unavailable</td>")
                 .append("<td class=\"").append(p.realizedPnl >= 0 ? "pos" : "neg").append("\">")
                 .append(Format.signedMoney(p.realizedPnl, cur, sym)).append("</td><td>—</td>");
            }
            b.append("</tr>");
        }

        // Totals row
        String tc = s.totalUnrealized >= 0 ? "pos" : "neg";
        b.append("</tbody><tfoot><tr><td colspan=\"4\">Total</td>")
         .append("<td>").append(Format.money(s.totalInvested, cur, sym)).append("</td>")
         .append("<td>").append(Format.money(s.totalCurrent, cur, sym)).append("</td>")
         .append("<td class=\"").append(tc).append("\">").append(Format.signedMoney(s.totalUnrealized, cur, sym)).append("</td>")
         .append("<td class=\"").append(tc).append("\">").append(Format.signedPct(s.totalUnrealizedPct, cur)).append("</td>")
         .append("<td class=\"").append(realCls).append("\">").append(Format.signedMoney(s.totalRealized, cur, sym)).append("</td>")
         .append("<td>100%</td></tr></tfoot></table></div></section>\n");

        b.append("<footer>Live prices via Yahoo Finance · weighted-average cost · ")
         .append("unrealized = held shares, realized = booked from sells. For demonstration only — not investment advice.</footer>\n")
         .append("</div>\n");

        // Chart data + script
        StringBuilder labels = new StringBuilder("[");
        StringBuilder values = new StringBuilder("[");
        boolean first = true;
        for (ReportBuilder.Row r : rep.rows) {
            if (!r.priced) continue;
            if (!first) { labels.append(','); values.append(','); }
            labels.append('"').append(esc(r.p.symbol)).append('"');
            values.append(String.format("%.2f", r.currentValue));
            first = false;
        }
        labels.append(']');
        values.append(']');

        b.append("<script>\n")
         .append("const labels = ").append(labels).append(";\n")
         .append("const values = ").append(values).append(";\n")
         .append(CHART_JS)
         .append("\n</script>\n</body>\n</html>");
        return b.toString();
    }

    private static String card(String label, String value, String delta, String cls) {
        StringBuilder c = new StringBuilder();
        c.append("<div class=\"card\"><div class=\"label\">").append(label).append("</div>");
        c.append("<div class=\"value");
        if ("pos".equals(cls) || "neg".equals(cls)) c.append(" sm ").append(cls);
        c.append("\">").append(value).append("</div>");
        if (delta != null) {
            String dcls = (cls == null) ? "muted" : cls;
            c.append("<div class=\"delta ").append(dcls).append("\">").append(delta).append("</div>");
        }
        return c.append("</div>").toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static final String CSS =
        ":root{--bg:#f4f6fb;--card:#fff;--ink:#0f172a;--muted:#64748b;--line:#e6e9f0;" +
        "--pos:#16a34a;--pos-bg:#e7f6ec;--neg:#dc2626;--neg-bg:#fdeaea;--accent:#4f46e5;" +
        "--shadow:0 1px 2px rgba(16,24,40,.04),0 6px 20px rgba(16,24,40,.06);}" +
        "*{box-sizing:border-box;}" +
        "body{margin:0;background:var(--bg);color:var(--ink);" +
        "font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;" +
        "-webkit-font-smoothing:antialiased;line-height:1.45;}" +
        ".wrap{max-width:1180px;margin:0 auto;padding:32px 20px 56px;}" +
        "header.page{display:flex;flex-wrap:wrap;align-items:flex-end;justify-content:space-between;gap:12px;margin-bottom:24px;}" +
        "h1{font-size:26px;margin:0;letter-spacing:-.4px;}" +
        ".sub{color:var(--muted);font-size:13px;margin-top:4px;}" +
        ".pill{display:inline-block;background:#eef2ff;color:var(--accent);border-radius:999px;padding:3px 10px;font-size:12px;font-weight:600;}" +
        ".cards{display:grid;grid-template-columns:repeat(4,1fr);gap:16px;margin-bottom:18px;}" +
        ".card{background:var(--card);border:1px solid var(--line);border-radius:14px;box-shadow:var(--shadow);padding:18px;}" +
        ".card .label{color:var(--muted);font-size:12.5px;font-weight:600;text-transform:uppercase;letter-spacing:.4px;}" +
        ".card .value{font-size:23px;font-weight:700;margin-top:6px;letter-spacing:-.3px;}" +
        ".card .value.sm{font-size:19px;}" +
        ".card .delta{font-size:13px;font-weight:600;margin-top:4px;}" +
        ".pos{color:var(--pos);}.neg{color:var(--neg);}" +
        ".chip{display:inline-block;padding:2px 8px;border-radius:7px;font-weight:600;font-size:12.5px;}" +
        ".chip.pos{background:var(--pos-bg);}.chip.neg{background:var(--neg-bg);}" +
        ".grid2{display:grid;grid-template-columns:340px 1fr;gap:16px;align-items:start;}" +
        ".card h2{font-size:14px;margin:0 0 14px;color:var(--muted);text-transform:uppercase;letter-spacing:.4px;}" +
        ".chart-box{position:relative;height:280px;}" +
        "table{width:100%;border-collapse:collapse;font-size:13.5px;}" +
        "th,td{padding:11px 9px;text-align:right;white-space:nowrap;}" +
        "th{color:var(--muted);font-size:11px;text-transform:uppercase;letter-spacing:.3px;border-bottom:1px solid var(--line);}" +
        "th:first-child,td:first-child{text-align:left;}" +
        "tbody tr{border-bottom:1px solid var(--line);}tbody tr:last-child{border-bottom:none;}" +
        "tbody tr:hover{background:#fafbff;}" +
        ".tkr{font-weight:700;}.isin{color:var(--muted);font-size:10.5px;font-weight:500;margin-top:2px;}" +
        ".alloc-bar{display:inline-block;height:6px;border-radius:4px;background:var(--accent);vertical-align:middle;margin-left:8px;opacity:.85;}" +
        "tfoot td{font-weight:700;border-top:2px solid var(--line);padding-top:13px;}" +
        ".muted{color:var(--muted);}" +
        "footer{color:var(--muted);font-size:12px;margin-top:22px;text-align:center;}" +
        "@media(max-width:900px){.cards{grid-template-columns:repeat(2,1fr);}.grid2{grid-template-columns:1fr;}.table-card{overflow-x:auto;}}";

    private static final String CHART_JS =
        "const palette=['#4f46e5','#06b6d4','#16a34a','#f59e0b','#ef4444','#8b5cf6','#ec4899','#14b8a6','#f97316','#64748b'];\n" +
        "if(labels.length){\n" +
        "  new Chart(document.getElementById('allocChart'),{\n" +
        "    type:'doughnut',\n" +
        "    data:{labels:labels,datasets:[{data:values,backgroundColor:palette,borderWidth:2,borderColor:'#fff'}]},\n" +
        "    options:{responsive:true,maintainAspectRatio:false,cutout:'62%',\n" +
        "      plugins:{legend:{position:'bottom',labels:{boxWidth:12,font:{size:11}}},\n" +
        "        tooltip:{callbacks:{label:function(c){var t=c.dataset.data.reduce(function(a,b){return a+b;},0);" +
        "var p=t?(c.parsed/t*100).toFixed(1):0;return ' '+c.label+': '+p+'%';}}}}}\n" +
        "  });\n" +
        "}";
}
