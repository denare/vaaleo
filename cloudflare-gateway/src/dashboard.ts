import type { AnalyticsSummary } from "./types";

function esc(value: string | number): string {
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function renderDashboardHtml(summary: AnalyticsSummary): string {
  const versionRows =
    summary.appVersions.length === 0
      ? `<tr><td colspan="2" class="muted">No opted-in installations recorded yet</td></tr>`
      : summary.appVersions
          .map(
            (v) =>
              `<tr><td><code>${esc(v.version)}</code></td><td class="num">${esc(v.installations)}</td></tr>`
          )
          .join("");

  const trendRows =
    summary.dailyTrend.length === 0
      ? `<tr><td colspan="6" class="muted">No request history yet</td></tr>`
      : summary.dailyTrend
          .map(
            (d) =>
              `<tr><td>${esc(d.day)}</td><td class="num">${esc(d.totalRequests)}</td><td class="num">${esc(d.aiRequests)}</td><td class="num">${esc(d.weatherRequests)}</td><td class="num">${esc(d.errorCount)}</td><td class="num">${esc(d.errorRatePercent)}%</td></tr>`
          )
          .join("");

  return `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>VaaLeo Private Usage Analytics</title>
<style>
  :root { color-scheme: light dark; --bg: #0f1419; --card: #182026; --text: #edf2f7; --muted: #9aa7b4; --accent: #38bdf8; --border: #2a3441; }
  @media (prefers-color-scheme: light) {
    :root { --bg: #f6f8fa; --card: #ffffff; --text: #141c24; --muted: #576473; --accent: #0284c7; --border: #d8e0e8; }
  }
  * { box-sizing: border-box; }
  body { margin: 0; font-family: system-ui, -apple-system, sans-serif; background: var(--bg); color: var(--text); padding: 20px; line-height: 1.45; }
  .wrap { max-width: 960px; margin: 0 auto; }
  h1 { margin: 0 0 6px; font-size: 1.5rem; }
  h2 { margin: 24px 0 10px; font-size: 1.05rem; }
  .muted { color: var(--muted); font-size: 0.9rem; }
  .note { background: var(--card); border: 1px solid var(--border); border-left: 4px solid var(--accent); padding: 12px 14px; border-radius: 8px; margin: 14px 0 20px; font-size: 0.9rem; }
  .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(175px, 1fr)); gap: 12px; }
  .card { background: var(--card); border: 1px solid var(--border); border-radius: 10px; padding: 14px; }
  .label { font-size: 0.8rem; color: var(--muted); text-transform: uppercase; letter-spacing: 0.04em; }
  .value { font-size: 1.6rem; font-weight: 700; margin-top: 4px; }
  table { width: 100%; border-collapse: collapse; background: var(--card); border: 1px solid var(--border); border-radius: 10px; overflow: hidden; }
  th, td { padding: 9px 12px; border-bottom: 1px solid var(--border); text-align: left; font-size: 0.9rem; }
  th { font-weight: 600; color: var(--muted); }
  td.num, th.num { text-align: right; font-variant-numeric: tabular-nums; }
  tr:last-child td { border-bottom: none; }
</style>
</head>
<body>
<div class="wrap">
  <h1>VaaLeo Private Usage Analytics</h1>
  <div class="muted">Read-only owner summary · Generated ${esc(summary.generatedAt)} · Individual activity retention: ${esc(summary.retentionDays)} days</div>
  <div class="note">${esc(summary.disclaimer)}</div>

  <h2>Opted-in Installations (Not Unique Human Users)</h2>
  <div class="grid">
    <div class="card"><div class="label">Opted-in (Active Window)</div><div class="value">${esc(summary.installations.optedInActive)}</div></div>
    <div class="card"><div class="label">Daily Active (DAI)</div><div class="value">${esc(summary.installations.dailyActive)}</div></div>
    <div class="card"><div class="label">Monthly Active (MAI)</div><div class="value">${esc(summary.installations.monthlyActive)}</div></div>
    <div class="card"><div class="label">Yearly Active (YAI)</div><div class="value">${esc(summary.installations.yearlyActive)}</div></div>
  </div>

  <h2>Gateway Requests &amp; Quotas</h2>
  <div class="grid">
    <div class="card"><div class="label">Today Total / Errors</div><div class="value">${esc(summary.requests.today.total)} / ${esc(summary.requests.today.errors)}</div><div class="muted">Error rate: ${esc(summary.requests.today.errorRatePercent)}%</div></div>
    <div class="card"><div class="label">30-Day AI / Weather</div><div class="value">${esc(summary.requests.last30Days.ai)} / ${esc(summary.requests.last30Days.weather)}</div><div class="muted">Total 30d: ${esc(summary.requests.last30Days.total)}</div></div>
    <div class="card"><div class="label">All-Time Total</div><div class="value">${esc(summary.requests.allTime.total)}</div><div class="muted">Error rate: ${esc(summary.requests.allTime.errorRatePercent)}%</div></div>
    <div class="card"><div class="label">AI Quota (Hr / Day)</div><div class="value">${esc(summary.quotas.aiHourlySpent)}/${esc(summary.quotas.aiHourlyCap)} · ${esc(summary.quotas.aiDailySpent)}/${esc(summary.quotas.aiDailyCap)}</div><div class="muted">Weather hr: ${esc(summary.quotas.weatherHourlySpent)}/${esc(summary.quotas.weatherHourlyCap)} · Cached cities: ${esc(summary.quotas.cachedCities)}</div></div>
  </div>

  <h2>App Version Distribution (Opted-in Installations)</h2>
  <table>
    <thead><tr><th>App Version</th><th class="num">Installations</th></tr></thead>
    <tbody>${versionRows}</tbody>
  </table>

  <h2>Daily Request Trend (Last 14 Days)</h2>
  <table>
    <thead><tr><th>Day (UTC)</th><th class="num">Total</th><th class="num">AI</th><th class="num">Weather</th><th class="num">Errors</th><th class="num">Error Rate</th></tr></thead>
    <tbody>${trendRows}</tbody>
  </table>
</div>
</body>
</html>`;
}
