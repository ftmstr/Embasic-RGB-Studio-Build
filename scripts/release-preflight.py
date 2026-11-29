#!/usr/bin/env python3
"""Offline source-only release preflight. Never signs, publishes, or authorizes release."""
import json, pathlib, re, sys, xml.etree.ElementTree as ET
root = pathlib.Path(__file__).resolve().parents[1]
android = '{http://schemas.android.com/apk/res/android}'
manifest = ET.parse(root / 'app/src/main/AndroidManifest.xml').getroot()
app = manifest.find('application')
workflow = (root / '.github/workflows/ci.yml').read_text()
refs = re.findall(r'uses:\s*([^\s#]+)', workflow)
providers = app.findall('provider') if app is not None else []
checks = {
    'source_manifest_no_declared_permissions': not any(e.tag.startswith('uses-permission') for e in manifest),
    'source_manifest_no_services_or_receivers': app is not None and not app.findall('service') and not app.findall('receiver'),
    'source_manifest_backup_disabled': app is not None and app.get(android+'allowBackup') == 'false',
    'source_shizuku_provider_permission': len(providers)==1 and providers[0].get(android+'name')=='rikka.shizuku.ShizukuProvider' and providers[0].get(android+'permission')=='android.permission.INTERACT_ACROSS_USERS_FULL',
    'ci_uses_read_only_contents': bool(re.search(r'^\s*contents:\s*read\s*$', workflow, re.M)),
    'ci_actions_full_sha_pinned': bool(refs) and all(re.fullmatch(r'[^@]+@[0-9a-f]{40}',r) for r in refs),
    'gradle_wrapper_present': all((root/p).is_file() for p in ['gradlew','gradlew.bat','gradle/wrapper/gradle-wrapper.jar','gradle/wrapper/gradle-wrapper.properties']),
    'dependency_verification_metadata_present': (root/'gradle/verification-metadata.xml').is_file(),
    'dependency_lockfiles_present': any(root.rglob('gradle.lockfile')),
}
result = {'scope':'source-only; no merged manifest or binary acceptance', 'checks':checks,
          'action_refs':refs,'decision':'NO_GO_RELEASE',
          'reason':'Independent release evidence and owner approval required; this diagnostic cannot authorize publication.'}
print(json.dumps(result,indent=2))
# Deliberately nonzero: no automated publication from source-only preflight.
sys.exit(2)
