#!/usr/bin/env bash
# Orion Thor Rust Core — Compilador optimizado (Debian 13 Canaima / Termux ARM64 / Linux)
set -euo pipefail

echo "==> Orion Thor Rust Core v3.0"
if ! command -v cargo >/dev/null 2>&1; then
  echo "Instalando Rust toolchain (rustup)..."
  curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs | sh -s -- -y
  # shellcheck source=/dev/null
  source "$HOME/.cargo/env"
fi

echo "==> Compilando binario optimizado (--release, LTO fat, opt-level 3)..."
cargo build --release

echo ""
echo "==> Listo: ./target/release/orion-thor-core"
echo "==> Para iniciar vinculado a Tailscale (0.0.0.0:8080):"
echo "    ORION_BIND=0.0.0.0:8080 ./target/release/orion-thor-core"
