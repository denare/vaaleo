"""Narrow credential-pattern gate. Prints paths only. Includes untracked sources."""
from pathlib import Path
import re
import subprocess
from zipfile import ZipFile

signatures = [
    rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',
    rb'(?<![\w-])sk-(?:proj-)?[a-zA-Z0-9_-]{30,}',
    rb'AKIA[A-Z0-9]{16}',
    rb'AIza[A-Za-z0-9_-]{35}',
    rb'gh[pousr]_[A-Za-z0-9]{35,}',
    rb'(?i)(?:password|api_key|secret_key|storePassword)\s*[:=]\s*["\x27][a-z0-9_+/=-]{12,}["\x27]',
]
patterns = [re.compile(pattern) for pattern in signatures]
hits = []
def check(label, data):
    if any(pattern.search(data) for pattern in patterns):
        hits.append(label)

sources = subprocess.check_output(['git', 'ls-files', '-co', '--exclude-standard','-z']).split(b'\0')
for source in filter(None, sources):
    path = Path(source.decode())
    if path.is_file():
        check(str(path),path.read_bytes())

for path in ['android/app/build/outputs/apk/debug/app-debug.apk',
             'android/app/build/outputs/bundle/release/app-release.aab',
             'backend/target/gateway-0.1.jar']:
    with ZipFile(path) as archive:
        for name in archive.namelist():
            if not name.endswith('.jar'):
                check(path + '/' + name, archive.read(name))
print('Source and first-level archive credential pattern hits:', len(hits))
if hits:
    raise SystemExit(str(hits))
