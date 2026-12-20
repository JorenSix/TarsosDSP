#!/bin/sh
# Run from the repository root with JDK 21. Keep generated files out of Git.
set -eu
mkdir -p build/pages
cp doc/index.html doc/style.css build/pages/
javadoc --release 11 -quiet -encoding UTF-8 -Xdoclint:all,-missing \
  -d build/pages/doc -doctitle 'TarsosDSP API' \
  --add-stylesheet doc/manual.css \
  -top '<a class="manual-home" href="{@docRoot}/../index.html">← TarsosDSP</a>' \
  --module-source-path 'TarsosDSP.core=core/src/main/java' \
  --module-source-path 'TarsosDSP.jvm=jvm/src/main/java' \
  --module TarsosDSP.core,TarsosDSP.jvm
# Check the links from the guide, including deep links into the API.
python3 - <<'PY'
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlsplit

class Links(HTMLParser):
    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if key in ('href', 'src') and not urlsplit(value).scheme:
                target = Path('build/pages') / urlsplit(value).path
                if target.is_dir():
                    target /= 'index.html'
                if not target.is_file():
                    raise SystemExit(f'Missing page asset: {target}')

Links().feed(Path('doc/index.html').read_text())
PY
