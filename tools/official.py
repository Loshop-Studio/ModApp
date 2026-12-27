"""Read a local APK as data, then optionally commit its five public metadata fields."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[1]
REPO = 'Loshop-Studio/ModApp'
REFERENCE = 'upstream/official.json'
PACKAGE = 'com.zykj.manage'
# SHA-256 of the signer's public certificate on the reference 1.0.32 package.
CERT = '251621699f8429c7108197d2b459199d6a66d7b51e39e680dd90d64d78e6a762'


def sha(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def sdk():
    root = os.getenv('ANDROID_HOME') or os.getenv('ANDROID_SDK_ROOT')
    return Path(root) if root else Path(os.environ.get('LOCALAPPDATA', '')) / 'Android' / 'Sdk'


def executable(name):
    path = sdk() / 'build-tools' / '35.0.0' / (name + ('.exe' if os.name == 'nt' else ''))
    if not path.is_file():
        raise SystemExit(f'Missing {path}; set ANDROID_HOME and install Android Build Tools 35.0.0.')
    return path


def run(*cmd):
    return subprocess.check_output([str(x) for x in cmd], cwd=ROOT).decode('utf-8', 'replace').strip()


def validate(item):
    if (not isinstance(item, dict) or set(item) != {'package', 'versionCode', 'versionName', 'sha256', 'certificateSha256'}
            or item['package'] != PACKAGE or item['certificateSha256'] != CERT
            or type(item['versionCode']) is not int or not 0 < item['versionCode'] <= 2100000000
            or not isinstance(item['versionName'], str) or not re.fullmatch(r'[0-9A-Za-z][0-9A-Za-z.+_-]{0,62}', item['versionName'])
            or not isinstance(item['sha256'], str) or not re.fullmatch('[0-9a-f]{64}', item['sha256'])):
        raise SystemExit('Unexpected metadata, package name or signing certificate. Nothing will be published.')
    return item


def inspect_apk(apk):
    apk = apk.resolve(strict=True)
    if not apk.is_file() or apk.suffix.lower() != '.apk':
        raise SystemExit('Choose one official .apk file.')
    aapt = executable('aapt2')
    digest = sha(apk)
    certs = run('java', '-jar', aapt.parent / 'lib/apksigner.jar', 'verify', '--print-certs', apk)
    signers = re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})\s*$', certs, re.M)
    if [s.lower() for s in signers] != [CERT]:
        raise SystemExit('The signing certificate differs from the reference. Verify any official key rotation manually.')
    info = run(aapt, 'dump', 'badging', apk)
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", info, re.M)
    if not package or sha(apk) != digest:
        raise SystemExit('The APK changed during inspection or has no readable version.')
    return validate({'package': package[1], 'versionCode': int(package[2]), 'versionName': package[3],
                     'sha256': digest, 'certificateSha256': CERT})


def submit(text, item):
    remote = run('git', 'remote', 'get-url', '--push', '--all', 'origin')
    if remote not in {f'git@github.com:{REPO}.git', f'https://github.com/{REPO}.git'}:
        raise SystemExit('Unexpected push target. Use a clone of ' + REPO + '.')
    if run('git', 'branch', '--show-current') != 'main' or run('git', 'status', '--porcelain', '--untracked-files=no'):
        raise SystemExit('Use a clean main branch. No tracked or staged edits allowed.')
    head = run('git', 'rev-parse', 'HEAD')
    if run('git', 'ls-remote', '--heads', 'origin', 'refs/heads/main').split()[:1] != [head]:
        raise SystemExit('Local and remote main differ. Review git status and synchronize before submitting.')
    dest = ROOT / REFERENCE
    if dest.parent.is_symlink() or dest.is_symlink() or not dest.resolve().is_relative_to(ROOT):
        raise SystemExit('Refusing a redirected output path.')
    if dest.exists():
        if not run('git', 'ls-files', '--', REFERENCE):
            raise SystemExit('Untracked reference file already exists. Move it aside before submitting.')
        if dest.read_text(encoding='utf-8') == text:
            print('Identical reference already submitted. To rebuild, choose Actions > Campus preview > Run workflow.')
            return
    dest.parent.mkdir(exist_ok=True)
    dest.write_text(text, encoding='utf-8', newline='\n')
    run('git', 'add', '--', REFERENCE)
    if run('git', 'diff', '--cached', '--name-only') != REFERENCE or run('git', 'show', ':' + REFERENCE) != text.strip():
        raise SystemExit('Unexpected staged content, refusing to publish. Review git status.')
    run('git', 'commit', '--only', '-m', 'Reference official version ' + item['versionName'], '--', REFERENCE)
    if (run('git', 'rev-parse', 'HEAD^') != head or run('git', 'diff', '--name-only', head, 'HEAD') != REFERENCE
            or run('git', 'show', 'HEAD:' + REFERENCE) != text.strip()):
        raise SystemExit('Unexpected local commit; no push was attempted.')
    run('git', 'push', 'origin', 'HEAD:refs/heads/main')
    print(f'Metadata submitted. See https://github.com/{REPO}/actions/workflows/preview.yml')


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('apk', type=Path)
    cli.add_argument('--push', action='store_true', help='Commit and push the fingerprint only. Default: inspect locally.')
    args = cli.parse_args()
    meta = inspect_apk(args.apk)
    payload = json.dumps(meta, indent=2, sort_keys=True) + '\n'
    print(payload, end='', flush=True)
    if args.push:
        submit(payload, meta)
