# SPDX-License-Identifier: GPL-3.0-only
"""Build checked, unsigned APKs without reading signing credentials."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
wrapper = [root / 'gradlew.bat'] if os.name == 'nt' else ['sh', root / 'gradlew']
output = root / 'build/unsigned'
parser = argparse.ArgumentParser()
parser.add_argument('edition', choices=['full', 'lite', 'all'], nargs='?', default='all')
args = parser.parse_args()


def run(*command):
    subprocess.run(command, cwd=root, check=True)


for edition in ('lite', 'full'):
    if args.edition not in ('all', edition):
        continue
    run(sys.executable, 'tools/prepare.py', edition)
    flavor = edition.title()
    run(*wrapper, f':app:test{flavor}DebugUnitTest', f':app:lint{flavor}Debug')
    for abi in (['arm64-v8a', 'x86_64'] if edition == 'full' else [None]):
        run(*wrapper, *([f'-PfullAbi={abi}'] if abi else []), f':app:assemble{flavor}Release')
        apk = root / f'app/build/outputs/apk/{edition}/release/app-{edition}-release-unsigned.apk'
        run(sys.executable, 'tools/verify_package.py', apk, '--edition', edition,
            *(['--abi', abi] if abi else []))
        output.mkdir(parents=True, exist_ok=True)
        package = output / f'Leve-{edition}-{abi or "universal"}-unsigned.apk'
        shutil.copyfile(apk, package)
        print(package.name, package.stat().st_size, hashlib.sha256(package.read_bytes()).hexdigest())

