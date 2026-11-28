const autocannon = require('autocannon');
const { randomUUID } = require('crypto');

const [url, duration, connections] = process.argv.slice(2);
const body = JSON.stringify({ sourceAccountId: 'PE-001', targetAccountId: 'PE-002', amount: 1.0, currency: 'PEN' });
const withNewKey = (request) => ({ ...request, headers: { ...request.headers, 'Idempotency-Key': randomUUID() } });

const run = autocannon({
  url, duration: Number(duration), connections: Number(connections),
  requests: [{ method: 'POST', path: '/transfers', body, headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${process.env.TOKEN}` }, setupRequest: withNewKey }],
}, (error, result) => {
  if (error) { console.error(error); process.exitCode = 1; return; }
  const summary = {
    requests: result.requests.total, rps: result.requests.average, non2xx: result.non2xx, errors: result.errors,
    latencyMs: { p50: result.latency.p50, p90: result.latency.p90, p99: result.latency.p99, max: result.latency.max },
  };
  console.log(JSON.stringify(summary, null, 2));
});
autocannon.track(run, { renderProgressBar: false });
