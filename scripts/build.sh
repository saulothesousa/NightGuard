#!/usr/bin/env bash
set -euo pipefail
ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
cd "$ROOT"
command -v java >/dev/null || { echo 'Instale Java 21 ou superior (Fedora: sudo dnf install java-25-openjdk-devel).'; exit 1; }
if command -v mvn >/dev/null; then MVN=$(command -v mvn); else
 MVN="$ROOT/.tools/apache-maven-3.9.11/bin/mvn"
 if [[ ! -x "$MVN" ]]; then
  command -v curl >/dev/null || { echo 'curl é necessário para obter o Maven.'; exit 1; }
  mkdir -p "$ROOT/.tools"
  URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.11/apache-maven-3.9.11-bin.tar.gz
  curl --fail --location --proto '=https' --tlsv1.2 "$URL" -o "$ROOT/.tools/maven.tar.gz"
  curl --fail --location --proto '=https' --tlsv1.2 "$URL.sha512" -o "$ROOT/.tools/maven.sha512"
  EXPECTED=$(awk '{print $1}' "$ROOT/.tools/maven.sha512")
  printf '%s  %s\n' "$EXPECTED" "$ROOT/.tools/maven.tar.gz" | sha512sum --check -
  tar -xzf "$ROOT/.tools/maven.tar.gz" -C "$ROOT/.tools"
 fi
fi
exec "$MVN" -B -Dmaven.repo.local="$ROOT/.tools/m2" verify
