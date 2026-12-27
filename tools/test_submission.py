"""Offline tests for submission tooling. No Android runtime or network access."""
import json
import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import official


def local(folder, *args):
    return subprocess.check_output(['git', *args], cwd=folder).decode().strip()


class Submission(unittest.TestCase):
    def setUp(self):
        self.ref = dict(package=official.PACKAGE, versionCode=32, versionName='1.0.32',
                        sha256='f' * 64, certificateSha256=official.CERT)

    def test_bad_metadata(self):
        for update in [{'package': 'other'}, {'sha256': 'X'}, {'versionName': 'bad\nline'},
                       {'certificateSha256': '0' * 64}, {'versionCode': True}, {'path': 'a.apk'}]:
            with self.subTest(update=update), self.assertRaises(SystemExit):
                official.validate(self.ref | update)

    def test_only_metadata_and_duplicate(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            local(root, 'init', '--quiet', '-b', 'main')
            local(root, 'config', 'user.name', 'Offline test')
            local(root, 'config', 'user.email', 'test@example.invalid')
            local(root, 'config', 'commit.gpgSign', 'false')
            local(root, 'config', 'core.autocrlf', 'false')
            local(root, 'commit', '--allow-empty', '--quiet', '-m', 'Base')
            start = local(root, 'rev-parse', 'HEAD')
            (root / 'unrelated.apk').write_bytes(b'not an APK')
            pushes = []

            def fake_remote(*cmd):
                if cmd[0:3] == ('git', 'remote', 'get-url'):
                    return f'git@github.com:{official.REPO}.git'
                if cmd[0:2] == ('git', 'ls-remote'):
                    return local(root, 'rev-parse', 'HEAD') + '\trefs/heads/main'
                if cmd[0:2] == ('git', 'push'):
                    pushes.append(cmd[2:])
                    return ''
                self.assertIn(cmd[1], {'branch','status','rev-parse','ls-files','add','diff','show','commit'})
                return local(root, *cmd[1:])

            data = json.dumps(self.ref, indent=2, sort_keys=True) + '\n'
            with patch.object(official, 'ROOT', root), patch.object(official, 'run', fake_remote):
                official.submit(data, self.ref)
                official.submit(data, self.ref)
                self.assertEqual(pushes, [('origin','HEAD:refs/heads/main')])
                self.assertEqual(local(root, 'diff', '--name-only', start, 'HEAD'), official.REFERENCE)
                self.assertEqual(local(root, 'show', 'HEAD:' + official.REFERENCE), data.strip())
                local(root, 'add', '--force', '--', 'unrelated.apk')
                with self.assertRaises(SystemExit):
                    official.submit(data, self.ref)
                self.assertEqual(len(pushes), 1)


if __name__ == '__main__':
    unittest.main()
