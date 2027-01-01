# SPDX-License-Identifier: GPL-3.0-only
"""Build the independent Arphic-licensed stroke data and Unicode reading index."""
from pathlib import Path
import hashlib, json, math, struct, zipfile, sys
root=Path(__file__).resolve().parents[1]
out=Path(sys.argv[1]) if len(sys.argv)>1 else root/'app/src/main/assets'
def checked(name,sha):
    path=root/'upstream'/name
    if hashlib.sha256(path.read_bytes()).hexdigest()!=sha:
        raise ValueError('Source mismatch: '+name)
    return path

def sample(stroke):
    length=[0.]
    for a,b in zip(stroke,stroke[1:]):
        length.append(length[-1]+math.dist(a,b))
    j=1
    for k in range(5):
        d=length[-1]*k/4
        while j<len(length)-1 and length[j]<d:
            j+=1
        if len(stroke)==1:
            yield stroke[0]
        else:
            t=(d-length[j-1])/max(1e-8,length[j]-length[j-1])
            yield [a+t*(b-a) for a,b in zip(stroke[j-1],stroke[j])]

source=checked('graphics.txt','a28c478b5178e98f67f510b2d52fde08a69dc664654ef43498253b9b764d46ee')
unihan=checked('unihan.zip','b8f000df69de7828d21326a2ffea462b04bc7560022989f7cc704f10521ef3e0')
readings={}
with zipfile.ZipFile(unihan) as z:
    for line in z.read('Unihan_Readings.txt').decode().splitlines():
        if not line.startswith('U+'): continue
        cp,key,value=line.split('\t')
        if key not in ('kMandarin','kTGHZ2013','kXHC1983','kHanyuPinlu','kHanyuPinyin'):continue
        readings.setdefault(chr(int(cp[2:],16)),{})[key]=value
characters=set()
with (out/'ink.bin').open('wb') as f,source.open(encoding='utf8') as raw:
    f.write(b'Leve 2026-12-31 | Make Me a Hanzi graphics.txt medians resampled, normalized and quantized by Leve. Arphic Public License, Copyright (C) 1999 Arphic Technology Co., Ltd. No warranty. See ARPHICPL.TXT.\n')
    for line in raw:
        record=json.loads(line)
        char=record['character']
        strokes=record['medians']
        if not strokes or not all(strokes):continue
        characters.add(char)
        points=[(x,-y) for s in strokes for x,y in sample(s)]
        xs,ys=zip(*points)
        # Preserve aspect ratio and center using the larger dimension.
        scale=max(max(xs)-min(xs),max(ys)-min(ys),1)
        mid=[(max(a)+min(a))/2 for a in (xs,ys)]
        f.write(struct.pack('>IB',ord(char),len(strokes)))
        f.write(bytes(round(127+250*(a-mid[k])/scale) for p in points for k,a in enumerate(p)))
with (out/'readings.tsv').open('w',encoding='utf8',newline='\n') as f:
    for char in sorted(characters):
        d=readings.get(char,{})
        parts=[]
        for key in ('kMandarin','kHanyuPinlu','kTGHZ2013','kXHC1983','kHanyuPinyin'):
            if key=='kHanyuPinyin' and parts:break
            for item in d.get(key,'').split():
                for py in item.split(':')[-1].split('(')[0].split(','):
                    if py and py not in parts:parts.append(py)
        if parts:f.write(char+'\t'+' · '.join(parts)+'\n')
print(len(characters),'stroke templates')

