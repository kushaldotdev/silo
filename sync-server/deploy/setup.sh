#!/bin/bash
set -e

# Install uv
curl -LsSf https://astral.sh/uv/install.sh | sh
source "$HOME/.cargo/env"

# Create user
useradd -r -s /bin/false silo || true

# Create dirs
mkdir -p /opt/silo-sync/data
chown -R silo:silo /opt/silo-sync

# Copy app files (assuming current dir is sync-server/)
cp -r app /opt/silo-sync/
cp pyproject.toml /opt/silo-sync/
cp uv.lock /opt/silo-sync/

# Install deps with uv
cd /opt/silo-sync
uv sync --frozen --no-dev

# Service
cp deploy/systemd/silo-sync.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable --now silo-sync

echo "Server running on port 8000. Data at /opt/silo-sync/data/"
