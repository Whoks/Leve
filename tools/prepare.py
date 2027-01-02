# SPDX-License-Identifier: GPL-3.0-only
"""Regenerate the public dataset. Run before Gradle, with Python 3.10+ and PyYAML."""
from pathlib import Path
import collections, hashlib, re, shutil, struct, subprocess, sys, unicodedata
import xml.etree.ElementTree as ET
import argparse, zipfile

root = Path(__file__).resolve().parents[1]
assets = root / 'app/src/main/assets'
cache = root / 'build/inputs'
cache.mkdir(parents=True, exist_ok=True)
hub = 'https://huggingface.co/PaddlePaddle/PP-OCRv5_mobile_rec_onnx/resolve/ed152b8b495f84de93cda5709d768548a9127622/'
maven = 'https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.22.0/'
aar = 'onnxruntime-android-1.22.0.aar'


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def fetch(url, name, expected):
    path = cache / name
    if not path.exists() or digest(path) != expected:
        tmp = path.with_suffix('.part')
        subprocess.run(['curl', '--fail', '--location', '--retry', '3', '--proto', '=https',
                        '--output', str(tmp), url + name], check=True)
        if digest(tmp) != expected:
            raise ValueError('Unexpected input: ' + name)
        tmp.replace(path)
    return path


args = argparse.ArgumentParser()
args.add_argument("edition", choices=["full", "lite"], nargs="?", default="full")
if args.parse_args().edition == "full":
    import yaml
    ocr = root / "app/src/full/assets"
    runtime = fetch(maven, aar, '04a4617a9c797cf49225595e45b5546081cb34c86ac817581141577d3b7dbfe2')
    model = fetch(hub, 'inference.onnx', 'da72dc72ca4dc220df0dfde68c1dedc31c58d3e76a25871122e5056227d50092')
    config = fetch(hub, 'inference.yml', '5dfeb2777f6d0db8177d8128a8acfcf6e6276dc4ac73ea3bf0dc06d6a5e85d8e')
    (root / 'app/libs').mkdir(exist_ok=True)
    shutil.copyfile(runtime, root / 'app/libs' / aar)
    shutil.copyfile(model, ocr / 'ppocrv5.onnx')
    labels = yaml.safe_load(config.read_bytes())['PostProcess']['character_dict']
    index = ocr / 'ppocrv5.idx'
    index.write_bytes(b''.join(struct.pack('>I', ord(c) if len(c) == 1 else 0)
                               for c in [''] + labels + [' ']))
    if digest(index) != '402ed2ff6693b6c4ab0f1e4067607867107b5608c57d790be081581ec3ab7d41':
        raise ValueError('Character index mismatch')
for tool in ('ink.py', 'english.py'):
    subprocess.run([sys.executable, str(root / 'tools' / tool)], check=True)


def latin(text):
    parts = unicodedata.normalize('NFD', text.lower()).replace('u\u0308', 'v')
    return ''.join(c for c in parts if not unicodedata.combining(c))


sounds = {}
for row in (assets / 'readings.tsv').read_text(encoding='utf8').splitlines():
    char, py = row.split('\t')
    sounds[char] = list(dict.fromkeys(p for p in map(latin, py.split(' · '))
                                      if re.fullmatch('[a-z]+', p)))
keys = str.maketrans('abcdefghijklmnopqrstuvwxyz', '22233344455566677778889999')
words = collections.defaultdict(dict)
initials = collections.defaultdict(dict)
syllables = set()


# Conversational repetitions get their own ranking, independent of single taps.
echoes = {pair: 100000 - i for i, pair in enumerate(
    'ha:哈 xi:嘻 la:啦 a:啊 en:嗯 o:哦 sha:啥 tu:突 he:呵 wu:呜 ma:嘛 '
    'ya:呀 ba:吧 e:呃 wa:哇 wo:我 le:乐 gu:咕'.split())}


def add(word, py, score):
    code = py.replace(' ', '')
    parts = py.split()
    syllables.update(parts)
    if len(parts) == len(word):
        short = ''.join(part[0] for part in parts)
        label = short + ':' + word
        for key in (short, short.translate(keys)):
            if len(word) == 1:
                key = '~' + key
                rank = echoes.get(py + ':' + word, score)
            else:
                rank = score
            initials[key][label] = max(rank, initials[key].get(label, 0))
    for key, label in ((code, word), (code.translate(keys), py.replace(' ', "'") + ':' + word)):
        words[key][label] = max(score, words[key].get(label, 0))
        if len(word) == 1:
            initials[key[0]][word] = max(score, initials[key[0]].get(word, 0))


# Unihan 16.0 kHanyuPinlu counts apply to a specific reading. Combine tones
# after normalizing to keyboard spelling, keeping manual preferences ahead.
counts = collections.Counter()
with zipfile.ZipFile(root / 'upstream/unihan.zip') as source:
    for line in source.read('Unihan_Readings.txt').decode().splitlines():
        if not line.startswith('U+') or '\tkHanyuPinlu\t' not in line:
            continue
        cp, _, data = line.split('\t')
        for py, frequency in re.findall(r'([^ ()]+)\((\d+)\)', data):
            counts[chr(int(cp[2:], 16)), latin(py)] += int(frequency)
for char, values in sounds.items():
    for i, py in enumerate(values):
        add(char, py, min(40000, 10 + counts[char, py]) if counts[char, py] else (10 if i == 0 else 1))
# Rime pinyin-simp, derived from Android Pinyin IME (Apache-2.0).
# Only take phrases. Keep the Unihan single-character table and explicit
# Leve preferences. See assets/PinyinSimp-NOTICE.txt for the changes.
pocket = root / 'upstream/rime-pinyin-simp'
for filename, expected in {
    'pinyin_simp.dict.yaml': 'e341598343a0f0f2035bb1aafc34a7f3bb7887deeecb3f60796262aaa2983e6b',
    'AUTHORS': 'f4cff0fcbca4668ac449c24a53be547e162bc60cce63fdc5d5906801a452edc4',
    'LICENSE': 'cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30',
    'AOSP-NOTICE': 'b5830d96fb5a7e7e7ebcc295f352846b4b998e78fdc8f9aa68e134d2e4b39986',
}.items():
    if digest(pocket / filename) != expected:
        raise ValueError('Unexpected pinyin-simp input: ' + filename)
phrase_count = 0
for line in (pocket / 'pinyin_simp.dict.yaml').read_text(encoding='utf8').splitlines():
    if not line or line.startswith('#') or '\t' not in line:
        continue
    word, py, weight = line.split('\t')
    if len(word) < 2:
        continue
    if not (re.fullmatch('[a-z]+( [a-z]+)*', py) and len(py.split()) == len(word)
            and weight.isdecimal()):
        raise ValueError('Invalid pinyin-simp entry for ' + word)
    add(word, py, min(40000, 1000 + int(weight)))
    phrase_count += 1
if phrase_count != 48078:
    raise ValueError('Unexpected number of pinyin-simp phrases')
print('Indexed', phrase_count, 'pinyin-simp phrase readings')
for i, entry in enumerate((root / 'upstream/basic.tsv').read_text(encoding='utf8').splitlines()):
    if entry.strip() and not entry.startswith('#'):
        word, py = entry.split('\t')
        add(word, py, 50000 - i)
with (assets / 'words').open('w', encoding='utf8', newline='\n') as out:
    for prefix, groups in (('', words), ('~', initials)):
        for key, values in sorted(groups.items()):
            ordered = sorted(values, key=lambda w: (-values[w], w))
            limit = 128 if not prefix else (80 if len(key) == 1 else 16)
            print(prefix + key, 0 if prefix else values[ordered[0]],
                  *ordered[:limit], file=out)
(assets / 'syllables').write_bytes(' '.join(sorted(syllables)).encode())
names = collections.defaultdict(dict)
for lang in ['zh', 'en']:
    for e in ET.parse(root / 'upstream' / (lang + '.xml')).iter('annotation'):
        glyph = e.get('cp', '').replace('\ufe0f', '')
        if not glyph or len(glyph) > 6 or not e.text:
            continue
        for w in e.text.split('|'):
            key = ''.join(w.lower().split())
            names[glyph][key] = None
            if lang == 'zh':
                names[glyph][''.join((sounds.get(c) or [c])[0] for c in key)] = None
with (assets / 'names.tsv').open('w', encoding='utf8', newline='\n') as out:
    for glyph, terms in names.items():
        print(glyph, ' '.join(terms), sep='\t', file=out)
print('Prepared', len(words), 'lookup keys')

