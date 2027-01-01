# SPDX-License-Identifier: GPL-3.0-only
"""Check the signed debug package against this source snapshot. No third-party dependencies."""
from pathlib import Path
from zipfile import ZipFile
import sys, hashlib, xml.etree.ElementTree as xml
project=Path(__file__).resolve().parents[1]
root=project/'app/src/main'
import argparse
parser = argparse.ArgumentParser()
parser.add_argument('apk', nargs='?', type=Path)
parser.add_argument('--edition', choices=['full','lite'], default='full')
parser.add_argument('--abi', choices=['arm64-v8a','x86_64'], default='arm64-v8a')
parser.add_argument('--application-id', default=next(
    line.split('=', 1)[1].strip() for line in (project/'gradle.properties').read_text().splitlines()
    if line.startswith('leveApplicationId=')))
args = parser.parse_args()
edition = args.edition
apk = args.apk or project / f'app/build/outputs/apk/{edition}/debug/app-{edition}-debug.apk'
def require(condition,msg):
    if not condition:raise SystemExit(msg)
a='{http://schemas.android.com/apk/res/android}'
manifest=xml.parse(root/'AndroidManifest.xml').getroot()
import os, subprocess
props=project/'local.properties'
local=next((line.split('=',1)[1].strip() for line in props.read_text().splitlines() if line.startswith('sdk.dir=')), '') if props.exists() else ''
sdk=Path(local.replace(chr(92)+':',':').replace(chr(92)*2,chr(92)) or os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT',''))
aapt=sdk/'build-tools/35.0.0'/('aapt.exe' if os.name=='nt' else 'aapt')
badging=subprocess.check_output([aapt,'dump','badging',apk]).decode('utf8')
require(badging.startswith(f"package: name='{args.application_id}'"), 'applicationId mismatch')
tree = subprocess.check_output([aapt, 'dump', 'xmltree', apk, 'AndroidManifest.xml']).decode('utf8')
require(f'"{args.application_id}.phrases"' in tree, 'Phrase editor task affinity mismatch')
for cls in ('Setup', 'Leaf', 'PhraseEditor'):
    require(f'"local.leaf.{cls}"' in tree, 'Missing Android component: ' + cls)
require("uses-permission:" not in badging,'Check merged manifest permissions')
require("sdkVersion:'26'" in badging and "targetSdkVersion:'35'" in badging,'SDK mismatch')
service=manifest.find('application/service')
require(service.get(a+'name')=='.Leaf' and service.get(a+'permission')=='android.permission.BIND_INPUT_METHOD','Unexpected IME')
require(not manifest.findall('uses-permission'),'Review permissions before packaging')
with ZipFile(apk) as z:
    require(not z.testzip(),'broken zip')
    names=set(z.namelist())
    require({'resources.arsc','AndroidManifest.xml','classes.dex'}<=names,'missing Android contents')
    require(not any(n.endswith(('.jks','.keystore','.zip','.yaml','.py','.jpg')) for n in names),'unexpected files')
    native={n.split('/')[1] for n in names if n.startswith('lib/') and n.endswith('.so')}
    if edition == 'full':
        require(native == {args.abi}, 'Unexpected ABI')
        for notice in ['Paddle-LICENSE.txt','OCR-NOTICE.txt','ORT-LICENSE.txt','ORT-ThirdPartyNotices.txt','Apache-2.0.txt']:
            require('assets/'+notice in names, 'Missing '+notice)
        for lib in ('libonnxruntime.so','libonnxruntime4j_jni.so'):
            require('lib/'+args.abi+'/'+lib in names,'ORT library missing')
        for filename,digest in [('ppocrv5.onnx','da72dc72ca4dc220df0dfde68c1dedc31c58d3e76a25871122e5056227d50092'),('ppocrv5.idx','402ed2ff6693b6c4ab0f1e4067607867107b5608c57d790be081581ec3ab7d41')]:
            require(hashlib.sha256(z.read('assets/'+filename)).hexdigest()==digest,'Model mismatch '+filename)
    else:
        require(not native, 'Lite contains native libraries')
        require(not any(n.endswith(('.idx','.onnx','.so')) for n in names), 'Model in Lite')
        require(not any(b'Lai/onnxruntime/' in z.read(n) for n in names if n.endswith('.dex')), 'ORT in Lite')
    for f in (root/'assets').iterdir():
        require(f.read_bytes()==z.read('assets/'+f.name),'asset mismatch '+f.name)
    for f in ['PinyinSimp-NOTICE.txt','PinyinSimp-AOSP-NOTICE.txt','SCOWL-LICENSE.txt','ARPHICPL.TXT','GPL-3.0.txt','THIRD_PARTY_NOTICES.txt','Unicode-LICENSE.txt','OpenCC-LICENSE.txt','Material-LICENSE.txt','Apache-2.0.txt','Unicode-NOTICE.txt','Material-NOTICE.txt','OpenCC-NOTICE.txt','OpenCC-AUTHORS.txt']:
        require('assets/'+f in names,'missing notices: '+f)
    require(z.read('assets/GPL-3.0.txt')==(project/'COPYING').read_bytes(),'GPL mismatch')
    pocket = project / 'upstream/rime-pinyin-simp'
    for source, target in [('LICENSE', 'Apache-2.0.txt'), ('AOSP-NOTICE', 'PinyinSimp-AOSP-NOTICE.txt')]:
        require(z.read('assets/'+target) == (pocket/source).read_bytes(), 'Pinyin notice mismatch: '+target)
    notice = z.read('assets/PinyinSimp-NOTICE.txt').decode('utf8')
    require(hashlib.sha256((pocket/'pinyin_simp.dict.yaml').read_bytes()).hexdigest() in notice,
            'Pinyin dictionary attribution out of date')
    require('PinyinSimp-NOTICE.txt' in z.read('assets/THIRD_PARTY_NOTICES.txt').decode('utf8'),
            'Missing attribution in main notices')
    dex=b''.join(z.read(n) for n in names if n.endswith('.dex'))
    for src in (root/'java/local/leaf').glob('*.java'):
        require(('Llocal/leaf/'+src.stem+';').encode() in dex,'module missing '+src.name)
print('APK audit OK',hashlib.sha256(apk.read_bytes()).hexdigest())

