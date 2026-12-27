"""Compile an independent preview APK. No Android runtime, Gradle or input APK required in CI."""
import argparse
import json
import os
import shutil
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory
import zipfile

from official import ROOT, REFERENCE, executable, inspect_apk, run, sdk, sha, validate

MOD = ROOT / 'mod'
KEY = ROOT / 'test-signing/PUBLIC-PREVIEW.p12'
KEY_HASH = '6f2a89b6632aaba87e77c5e4d805b4ff32882317cccca5aa701e719761f785bc'


def command(*args):
    subprocess.run([str(s) for s in args], cwd=ROOT, check=True)


def compile_apk(work, version, code):
    aapt = executable('aapt2')
    android = sdk() / 'platforms/android-35/android.jar'
    if not android.is_file() or sha(KEY) != KEY_HASH:
        raise SystemExit('Missing platform 35 or unexpected public preview fixture.')
    lib = aapt.parent / 'lib'
    classes, gen, dex = (work / name for name in ('classes', 'gen', 'dex'))
    for folder in (classes, gen, dex):
        folder.mkdir()
    resources, base, aligned, signed = (work / name for name in ('resources.zip', 'base.apk', 'aligned.apk', 'signed.apk'))
    command(aapt, 'compile', '--dir', MOD / 'res', '-o', resources)
    command(aapt, 'link', '-o', base, '-I', android, '--manifest', MOD / 'AndroidManifest.xml',
            '--version-code', code, '--version-name', version, '--custom-package', 'org.localcampus.desk',
            '--java', gen, resources)
    units = sorted((MOD / 'src').rglob('*.java')) + sorted(gen.rglob('*.java'))
    command('javac', '-encoding', 'UTF-8', '-proc:none', '--release', '8', '-Xlint:all,-deprecation,-options',
            '-classpath', android, '-d', classes, *units)
    jar = work / 'classes.jar'
    command('jar', 'cf', jar, '-C', classes, '.')
    command('java', '-cp', lib / 'd8.jar', 'com.android.tools.r8.D8', '--release', '--min-api', '24',
            '--lib', android, '--output', dex, jar)
    raw = dex / 'classes.dex'
    command(executable('dexdump'), '-c', raw)
    with zipfile.ZipFile(base, 'a') as z:
        z.write(raw, 'classes.dex', compress_type=zipfile.ZIP_DEFLATED)
    align = executable('zipalign')
    command(align, '-p', '4', base, aligned)
    signer = ['java', '-jar', lib / 'apksigner.jar']
    # Deliberately public fixture for this test package only. No production signing path in CI.
    command(*signer, 'sign', '--ks', KEY, '--ks-key-alias', 'preview', '--ks-pass', 'pass:public-preview-only',
            '--v4-signing-enabled', 'false', '--out', signed, aligned)
    command(*signer, 'verify', '--verbose', '--print-certs', signed)
    command(align, '-c', '-p', '4', signed)
    package = run(aapt, 'dump', 'badging', signed).splitlines()[0]
    if not package.startswith(f"package: name='org.localcampus.desk.preview' versionCode='{code}' versionName='{version}'"):
        raise SystemExit('Unexpected package name or version')
    print(package, flush=True)
    command(sys.executable, MOD / 'verify.py', signed, raw, aapt)
    return signed


def build(ref, number, attempt):
    if not (0 <= number <= 20000000 and 1 <= attempt <= 99):
        raise SystemExit('Invalid build or attempt number.')
    code = number * 100 + attempt
    revision = f'{number}.{attempt}'
    version = f"preview.{revision}-ref{ref['versionCode']}"
    dist = ROOT / 'dist'
    dist.mkdir(exist_ok=True)
    apk = dist / f'Campus-{version}.apk'
    with TemporaryDirectory(prefix='campus-') as folder:
        signed = compile_apk(Path(folder), version, code)
        shutil.copyfile(signed, apk)
    digest = sha(apk)
    (dist / 'SHA256SUMS').write_text(f'{digest}  {apk.name}\n', encoding='utf-8', newline='\n')
    (dist / 'reference.json').write_text(json.dumps(ref, sort_keys=True, indent=2) + '\n', encoding='utf-8')
    notes = (f"晴屿桌面 · 独立离线测试版 `{revision}`，Android 7.0 及以上。\n\n"
             "**公开测试签名，不能验证发布者身份。仅用于测试，请勿在其中保存敏感信息。**\n\n"
             "此 APK 从本仓库源码独立编译，不包含官方安装包及其代码，不登录、不上报。"
             "仅静态检查了 APK 的清单、签名、DEX 与引用；未运行应用。\n\n"
             f"参考版本：`{ref['package']}` / `{ref['versionName']}` ({ref['versionCode']})，"
             "版本指纹由提交者在本地提取，CI 未收到官方 APK。\n\n"
             f"测试 APK SHA-256：`{digest}`\n")
    (dist / 'notes.md').write_text(notes, encoding='utf-8')
    print(f'{apk.name}: {digest}')


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--local-apk', type=Path, help='Local static build before first submission. Never sent to CI.')
    args = cli.parse_args()
    if args.local_apk:
        reference = inspect_apk(args.local_apk)
    else:
        source = ROOT / REFERENCE
        if not source.is_file() or source.is_symlink() or source.stat().st_size > 2048:
            raise SystemExit('Submit a reference with submit-apk.cmd before running this workflow.')
        reference = validate(json.loads(source.read_text(encoding='utf-8')))
    build(reference, int(os.getenv('GITHUB_RUN_NUMBER', '0')), int(os.getenv('GITHUB_RUN_ATTEMPT', '1')))
