"""Static artifact checks only. Android code is never loaded or run."""
import hashlib
import json
import re
import struct
import subprocess
import sys
import zipfile
import zlib
from pathlib import Path


def require(condition, message):
    if not condition:
        raise SystemExit('FAILED: ' + message)
    print('PASS:', message)


def tables(dex):
    count, offset, type_count, type_start = struct.unpack_from('<IIII', dex, 56)
    strings = []
    for idx in range(count):
        p, = struct.unpack_from('<I', dex, offset + idx * 4)
        while dex[p] & 128:
            p += 1
        p += 1
        strings.append(dex[p:dex.index(0, p)].decode('utf-8', errors='replace'))
    types = [strings[struct.unpack_from('<I', dex, type_start + n * 4)[0]] for n in range(type_count)]
    return strings, types


def check(apk, raw_dex, aapt):
    manifest = subprocess.check_output([str(aapt), 'dump', 'xmltree', str(apk), '--file', 'AndroidManifest.xml'])
    require(set(re.findall(rb'android\.permission\.[A-Z_]+', manifest)) == {b'android.permission.QUERY_ALL_PACKAGES'}
            and manifest.count(b'E: uses-permission') == 1, 'only package visibility permission; no INTERNET')
    require(all(t in manifest for t in [b'org.localcampus.desk.preview', b'android.intent.category.LAUNCHER',
            b'android.intent.category.HOME', b'.DeskActivity']) and manifest.count(b'E: activity ') == 1,
            'independent app, one activity, HOME and LAUNCHER entries')
    with zipfile.ZipFile(apk) as archive:
        require(archive.testzip() is None, 'ZIP CRCs')
        names = archive.namelist()
        require(len(names) == len(set(names)) and all(n in {'AndroidManifest.xml', 'classes.dex', 'resources.arsc',
                'res/drawable/campus.xml'} or n.startswith('META-INF/') for n in names), 'single DEX, no bundled libraries or nested APK')
        dex = archive.read('classes.dex')
    require(dex == raw_dex.read_bytes(), 'packaged DEX byte-for-byte identical to D8 output')
    require(dex[:8] == b'dex\n037\0' and len(dex) == struct.unpack_from('<I', dex, 32)[0]
            and zlib.adler32(dex[12:]) == struct.unpack_from('<I', dex, 8)[0]
            and hashlib.sha1(dex[32:]).digest() == dex[12:32], 'DEX header, size, Adler-32 and SHA-1')
    strings, types = tables(dex)
    require(all('Lorg/localcampus/desk/' + cls + ';' in types for cls in
                ['DeskActivity', 'EnvironmentCheck', 'AppCatalog', 'Picker', 'SchoolInfo']), 'desktop components')
    require(not any(t.startswith(('Ljava/net/', 'Landroid/webkit/', 'Ldalvik/system/', 'Lcom/zykj/',
                                'Lde/robv/android/xposed/')) for t in types), 'no networking, WebView, original app or hooking dependencies')
    require(all(k in strings for k in ['name', 'schoolName', 'schoolShortName', 'result', 'data', 'linspirer',
                'getInstalledApplications', 'queryIntentActivities']), 'expected static field names and package checks')
    examples = [s for s in strings if s.startswith('{"name":') and 'webServer' in s]
    require(len(examples) == 1 and set(json.loads(examples[0])) == {'name', 'server', 'lcid', 'webServer'},
            'embedded demonstration JSON has expected four top-level fields')
    require(not any(re.search(r'https?://(?![a-z]+\.example\.invalid["/])', s) for s in strings),
            'no real server URL in DEX strings')


if __name__ == '__main__':
    check(*map(Path, sys.argv[1:]))
