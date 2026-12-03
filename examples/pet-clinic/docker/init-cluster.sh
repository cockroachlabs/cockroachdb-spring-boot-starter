#!/usr/bin/env bash
# Initializes the 9-node cluster (idempotent) and creates the multi-region
# petclinic database. Runs inside a cockroach container on the cluster network.
set -euo pipefail

HOST=${INIT_HOST:-roach-nyc-1}

echo "Waiting for ${HOST}..."
until cockroach init --insecure --host="${HOST}" 2>/tmp/init.err; do
  grep -q "already been initialized" /tmp/init.err && break
  sleep 2
done

echo "Waiting for all 9 nodes to be live..."
live_nodes() {
  cockroach node status --insecure --host="${HOST}" --format=tsv 2>/dev/null \
    | awk -F'\t' 'NR > 1 && $NF == "true"' | wc -l
}
until [ "$(live_nodes)" -ge 9 ]; do
  sleep 2
done

cockroach sql --insecure --host="${HOST}" <<'SQL'
CREATE DATABASE IF NOT EXISTS petclinic
  PRIMARY REGION "us-east1"
  REGIONS "us-west1", "europe-west1"
  SURVIVE ZONE FAILURE;
SHOW REGIONS FROM DATABASE petclinic;
SQL

echo "Cluster ready."
