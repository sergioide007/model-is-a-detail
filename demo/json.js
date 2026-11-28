const [, , command, argument] = process.argv;
let input = '';

const read = {
  get: (o, path) => console.log(String(path.split('.').reduce((a, k) => (a == null ? a : a[k]), o))),
  pretty: (o) => console.log(JSON.stringify(o, null, 2)),
  transfer: (o) => {
    const { amount, currency } = o.order.amount;
    console.log(`${o.status.padEnd(9)} ${amount} ${currency}  ${o.order.sourceAccountId} -> ${o.order.targetAccountId}`);
    console.log(`  id     ${o.id}`);
    console.log(`  reason ${o.reason}`);
  },
  screening: (o) => {
    console.log(`decision    ${o.decision}`);
    console.log(`reason      ${o.reason}`);
    console.log(`answered by ${o.answeredBy}`);
    console.log(`prompt      ${o.promptReference}`);
    console.log(`clauses     ${o.policyClauseIds.join(', ')}`);
    console.log(`decided at  ${o.decidedAt}`);
  },
  account: (o) => console.log(`${o.id}  ${o.holder.padEnd(28)} ${o.balance.amount} ${o.balance.currency}`),
  usage: (o) => console.log(`calls ${o.calls}   spent $${o.spentUsd}   budget $${o.budgetUsd}`),
  settlement: (o) => console.log(`settled ${o.transfersProcessed} transfer(s)`),
  clauses: (o) => o.forEach((c) => console.log(`${c.id}  ${c.title}`)),
  memory: (o) => {
    const area = (a) => (a.usedMb == null ? 'n/a' : `${a.usedMb}/${a.maxMb ?? '-'} MB${a.percentOfMax == null ? '' : ` ${a.percentOfMax}%`}`);
    const time = o.at.substring(11, 19);
    console.log(`${time}  heap ${area(o.heap).padEnd(20)} non-heap ${area(o.nonHeap).padEnd(14)} container ${area(o.container).padEnd(20)} threads ${o.platformThreads}  gc ${o.gcCollections}/${o.gcAccumulatedMs}ms`);
  },
};

process.stdin.on('data', (chunk) => (input += chunk)).on('end', () => {
  const body = JSON.parse(input);
  if (body.detail && body.status >= 400) {
    console.log(`ERROR ${body.status} ${body.title}: ${body.detail}`);
    process.exit(1);
  }
  read[command](body, argument);
});
