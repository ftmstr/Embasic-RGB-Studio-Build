#!/usr/bin/env python3
"""Host-only negative test: a fake download must not reach unzip."""
import os, pathlib, subprocess, tempfile
script = pathlib.Path(__file__).resolve().with_name('prepare-gradle.sh')
with tempfile.TemporaryDirectory() as d:
    p = pathlib.Path(d)
    b = p / 'bin'; b.mkdir()
    tmp = p / 'tmp'; tmp.mkdir()
    marker = p / 'unzip-called'
    (b / 'curl').write_text('#!/bin/bash\nwhile (($#)); do if [[ "$1" == --output ]]; then shift; printf "wrong bytes" > "$1"; fi; shift; done\n')
    (b / 'unzip').write_text('#!/bin/bash\ntouch "$MARKER"\nexit 99\n')
    for f in b.iterdir(): f.chmod(0o755)
    r = subprocess.run(['bash', str(script)], env={**os.environ, 'PATH': str(b) + ':' + os.environ['PATH'], 'RUNNER_TEMP': str(tmp), 'MARKER': str(marker)}, capture_output=True, text=True)
    assert r.returncode != 0 and not marker.exists() and not list(tmp.iterdir()) and not r.stdout
    print('PASS: corrupt mock archive rejected before unzip; cleaned; no executable path')
    print('Mock return code:', r.returncode)
