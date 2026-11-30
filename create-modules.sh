#!/usr/bin/env bash
set -euo pipefail

if [[ ! -f "pom.xml" || ! -d "jdk" || ! -d "aws" ]]; then
  echo "Error: Run this script from the repository root (~/mydev/festival-tap/persistence)." >&2
  exit 1
fi

for mod_file in jdk/src/main/java/module-info.java aws/src/main/java/module-info.java; do
  if [[ -f "${mod_file}" ]]; then
    python3 - "${mod_file}" << 'PY'
import re, sys
from pathlib import Path

p = Path(sys.argv[1])
text = p.read_text(encoding="utf-8")
text = re.sub(r"\{@link\s+PersistenceEngine\}", "{@link com.festivaltap.persistence.PersistenceEngine}", text)
text = re.sub(r"\{@link\s+Persistence\.Adapters\}", "{@link com.festivaltap.persistence.Persistence.Adapters}", text)
text = re.sub(r"\{@link\s+Persistence\}", "{@link com.festivaltap.persistence.Persistence}", text)
p.write_text(text, encoding="utf-8")
PY
    echo "Updated ${mod_file}"
  fi
done

git status
git add -A
git commit -m "fix(javadoc): qualify Persistence links in module-info Javadocs"
git push origin main