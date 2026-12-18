#!/usr/bin/env bash
set -euo pipefail

mvn -B -f "$(dirname "$0")/../backend/pom.xml" verify
