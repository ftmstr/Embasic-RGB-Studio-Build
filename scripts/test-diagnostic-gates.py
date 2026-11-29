#!/usr/bin/env python3
"""Host-only guards; no toolchain mocks and no Android build claims."""
import os, pathlib, shutil, subprocess, tempfile
source = pathlib.Path(__file__).resolve().with_name('diagnostic-build.sh')
with tempfile.TemporaryDirectory(prefix='ers-gate-test-') as tmp:
    root = pathlib.Path(tmp)
    repo = root / 'repo'; repo.mkdir(); (repo/'scripts').mkdir()
    shutil.copy2(source, repo/'scripts'/'diagnostic-build.sh')
    def git(*a):
        return subprocess.check_output(['git','-C',str(repo),*a], stderr=subprocess.STDOUT, text=True).strip()
    git('init','-q'); git('add','.'); git('-c','user.name=Test','-c','user.email=test@example.invalid','commit','-qm','fixture')
    head=git('rev-parse','HEAD')
    env=dict(os.environ, TMPDIR=tmp); env.pop('JAVA_HOME',None); env.pop('ANDROID_HOME',None)
    def run(*a):
        return subprocess.run(['bash',str(repo/'scripts'/'diagnostic-build.sh'),*a], env=env, capture_output=True,text=True)
    for label,args,code,msg in [('malformed SHA',('--check','bad'),64,'Usage:'),('wrong HEAD',('--build','0'*40),65,'exact HEAD mismatch'),('absent toolchain',('--build',head),67,'toolchain prerequisites')]:
        r=run(*args); assert r.returncode==code and msg in r.stdout+r.stderr,(label,r); print('PASS HOST GUARD',label)
    (repo/'untracked.txt').write_text('fixture')
    r=run('--build',head); assert r.returncode==66 and 'not clean' in r.stderr; print('PASS HOST GUARD dirty checkout')
    assert not list(root.rglob('*.apk')); assert not list(root.rglob('build.log')); print('PASS HOST GUARD no APK or build invoked')
