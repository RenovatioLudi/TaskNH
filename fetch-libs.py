#!/usr/bin/env python3
"""Downloads the mods TaskNH compiles against (never bundled) into libs/maven, as local:<name>-<loader>:<mc>.

libs.txt lists "mc loader name version url sha1". Jars nested in them (the JourneyMap API, XaeroLib) are unpacked as
local:journeymapapi-<loader>:<mc> and local:xaerolib-<loader>:<mc>. Run once before the first build."""
import hashlib
import io
import pathlib
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parent
NESTED = {'journeymap-api': 'journeymapapi', 'xaerolib': 'xaerolib'}


def place(name, loader, mc, data):
    folder = ROOT / 'libs' / 'maven' / 'local' / f'{name}-{loader}' / mc
    folder.mkdir(parents=True, exist_ok=True)
    (folder / f'{name}-{loader}-{mc}.jar').write_bytes(data)


for line in (ROOT / 'libs.txt').read_text().split('\n'):
    if not line or line.startswith('#'):
        continue
    mc, loader, name, _, url, sha1 = line.split()
    target = ROOT / 'libs' / 'maven' / 'local' / f'{name}-{loader}' / mc / f'{name}-{loader}-{mc}.jar'
    if target.is_file() and hashlib.sha1(target.read_bytes()).hexdigest() == sha1:
        data = target.read_bytes()
    else:
        request = urllib.request.Request(url, headers={'User-Agent': 'qol-port-build/1.0'})
        data = urllib.request.urlopen(request).read()
        if hashlib.sha1(data).hexdigest() != sha1:
            raise SystemExit(f'checksum mismatch: {url}')
        place(name, loader, mc, data)
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        for entry in jar.namelist():
            base = entry.rsplit('/', 1)[-1]
            for prefix, nested in NESTED.items():
                if base.startswith(prefix) and base.endswith('.jar'):
                    place(nested, loader, mc, jar.read(entry))
    print('ok', mc, loader, name)
