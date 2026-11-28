#!/usr/bin/env bash
# Usage: demo/transfer.sh <idempotency-key> <source-account> <target-account> <amount>
curl -s -X POST "${BANK_URL:-http://localhost:8080}/transfers" \
     -H "Content-Type: application/json" -H "Idempotency-Key: $1" \
     -d "{\"sourceAccountId\":\"$2\",\"targetAccountId\":\"$3\",\"amount\":$4,\"currency\":\"PEN\"}"
echo
