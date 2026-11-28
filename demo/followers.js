// Thousands of clients follow transfers live (GET /transfers/{id}/events) while an analyst rejects them.
// Measures how long each pushed REJECTED event takes to reach every follower.
//   node followers.js <baseUrl> <customerToken> <analystToken> <followers> <transfers>
const http = require('http');

const [base, customerToken, analystToken, followerCount, transferCount] = process.argv.slice(2);
const FOLLOWERS = Number(followerCount);
const TRANSFERS = Number(transferCount);

function call(method, path, token, body, extra = {}) {
  return new Promise((resolve, reject) => {
    const request = http.request(base + path, { method, agent: false, headers: {
      Authorization: 'Bearer ' + token, 'Content-Type': 'application/json', ...extra } }, response => {
      let data = '';
      response.on('data', chunk => data += chunk);
      response.on('end', () => resolve({ status: response.statusCode, body: data ? JSON.parse(data) : null }));
    });
    request.on('error', reject);
    request.end(body ? JSON.stringify(body) : undefined);
  });
}

async function heldTransfer(n) {
  const order = { sourceAccountId: 'PE-001', targetAccountId: 'PE-002', amount: 10500, currency: 'PEN' };
  const created = await call('POST', '/transfers', customerToken, order, { 'Idempotency-Key': `followers-${Date.now()}-${n}` });
  for (;;) {
    const now = await call('GET', `/transfers/${created.body.id}/decision?waitSeconds=10`, analystToken);
    if (!['RECEIVED', 'SCREENING'].includes(now.body.status)) return { id: created.body.id, status: now.body.status };
  }
}

function follow(transfer, stats) {
  return new Promise(resolve => {
    const request = http.get(`${base}/transfers/${transfer.id}/events`, { agent: false, headers: {
      Authorization: 'Bearer ' + analystToken, Accept: 'text/event-stream' } }, response => {
      let buffer = '';
      response.on('data', chunk => {
        buffer += chunk;
        let cut;
        while ((cut = buffer.indexOf('\n\n')) >= 0) {
          const event = buffer.slice(0, cut); buffer = buffer.slice(cut + 2);
          const status = (event.match(/"status":"(\w+)"/) || [])[1];
          if (status === 'HELD' && !stats.connected.has(request)) { stats.connected.add(request); resolve(); }
          if (status === 'REJECTED') stats.latencies.push(Date.now() - transfer.rejectedAt);
        }
      });
      response.on('end', () => { stats.endedByThemselves++; });
    });
    request.on('error', error => { stats.errors.push(error.code || error.message); resolve(); });
  });
}

function percentile(sorted, p) {
  return sorted.length ? sorted[Math.min(sorted.length - 1, Math.ceil(p / 100 * sorted.length) - 1)] : NaN;
}

async function main() {
  const transfers = (await Promise.all([...Array(TRANSFERS).keys()].map(heldTransfer))).filter(t => t.status === 'HELD');
  console.log(`held transfers ready: ${transfers.length}/${TRANSFERS}`);
  const stats = { connected: new Set(), latencies: [], errors: [], endedByThemselves: 0 };
  const connecting = Date.now();
  await Promise.all([...Array(FOLLOWERS).keys()].map(n => follow(transfers[n % transfers.length], stats)));
  console.log(`followers connected: ${stats.connected.size}/${FOLLOWERS} in ${Date.now() - connecting} ms, errors: ${stats.errors.length}`);
  for (const transfer of transfers) {
    transfer.rejectedAt = Date.now();
    await call('POST', `/transfers/${transfer.id}/reject`, analystToken);
  }
  const deadline = Date.now() + 15000;
  while (stats.latencies.length < stats.connected.size && Date.now() < deadline) await new Promise(r => setTimeout(r, 100));
  await new Promise(r => setTimeout(r, 500));
  const sorted = stats.latencies.sort((a, b) => a - b);
  console.log(`REJECTED delivered: ${sorted.length}/${stats.connected.size}; streams closed by the server: ${stats.endedByThemselves}`);
  console.log(`push latency ms (reject sent -> event received): p50 ${percentile(sorted, 50)}  p95 ${percentile(sorted, 95)}  p99 ${percentile(sorted, 99)}  max ${sorted[sorted.length - 1]}`);
  if (stats.errors.length) console.log('errors:', [...new Set(stats.errors)].join(', '));
  process.exit(0);
}

main().catch(error => { console.error(error); process.exit(1); });
