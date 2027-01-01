# SPDX-License-Identifier: GPL-3.0-only
"""SCOWL, US English, ordered by vocabulary size tier then length."""
from pathlib import Path
import tarfile,hashlib,sys,re
root=Path(__file__).resolve().parents[1]
out=Path(sys.argv[1]) if len(sys.argv)>1 else root/'app/src/main/assets'
archive=root/'upstream/scowl.tar.gz'
if hashlib.sha256(archive.read_bytes()).hexdigest()!='5587667caa20c4891390c2d42dbb4d5c4c3f41bee77af1457ece3ba23fb859cc':
    raise ValueError('SCOWL checksum')
words=dict.fromkeys("the to and of a in is you it that for on with this my your are can be from have hello help how here hey home he her his him happy good great morning night thanks thank please there they their then these world work what when where why who would will well we were welcome today tomorrow time yes no not now new nice next know just love like have want some something see sorry say send soon sure still think about all also back because best better both by call come could day did do does done down don don't email english every first free friend get give going go had has has hello hi hope if into last let make many may more most much need never okay only one other our out over people really right same should so take tell text than too two up us very way which while without year you're i'm it's can't i'll keyboard android input method computer apple application code development".split())
with tarfile.open(archive) as tar:
    prefix='scowl-2020.12.07/'
    notice=tar.extractfile(prefix+'Copyright').read()
    (out/'SCOWL-LICENSE.txt').write_bytes(notice)
    for level in (10,20,35,40,50,55,60):
        group=set()
        for lang in ('english','american'):
            path=f'{prefix}final/{lang}-words.{level}'
            if path not in tar.getnames():continue
            for w in tar.extractfile(path).read().decode('latin1').splitlines():
                if re.fullmatch("[a-z]{2,28}('[a-z]+)?",w) and not w.endswith("'s"):group.add(w)
        for w in sorted(group,key=lambda w:(len(w),w)):words[w]=None
(out/'english.lex').write_bytes(('\n'.join(words)+'\n').encode())
print(len(words),'English entries')

