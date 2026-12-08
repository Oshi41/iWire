#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
src=common/src/main/java/o41i/uc/api/network
javac --release 21 -d "$out" "$src/NetworkGraph.java" "$src/NetworkSettings.java" common/src/test/java/o41i/uc/api/network/NetworkGraphStandaloneTest.java
java -cp "$out" o41i.uc.api.network.NetworkGraphStandaloneTest
