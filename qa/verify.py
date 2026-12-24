"""Offline packaging and translation guards. Run from project root with Python 3."""
import hashlib
from pathlib import Path
from xml.etree import ElementTree
from zipfile import ZipFile

app = Path('android/app')
def resources(folder):
    entries = ElementTree.parse(app / 'src/main/res' / folder / 'strings.xml').getroot()
    values = {entry.attrib['name']: entry.text for entry in entries}
    assert len(values) == len(entries)
    assert all(values.values())
    return values

english = resources('values')
swahili = resources('values-sw')
assert english.keys() == swahili.keys()
for key in english:
    assert english[key].count('|') == swahili[key].count('|'), key
print(len(english), 'paired strings, all choice counts match')

for path, required in [
    (app / 'build/outputs/apk/debug/app-debug.apk', 'AndroidManifest.xml'),
    (app / 'build/outputs/bundle/release/app-release.aab', 'base/manifest/AndroidManifest.xml'),
    (Path('backend/target/gateway-0.1.jar'), 'BOOT-INF/classes/tz/vaaleo/Gateway.class')
]:
    with ZipFile(path) as archive:
        assert archive.testzip() is None
        assert required in archive.namelist()
        if path.suffix == '.aab':
            assert not any(s.upper().endswith(('.RSA','.DSA','.EC','.SF')) for s in archive.namelist())
    print(hashlib.sha256(path.read_bytes()).hexdigest(), path)
