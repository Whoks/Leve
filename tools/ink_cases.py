# SPDX-License-Identifier: GPL-3.0-only
"""Write synthetic, joined stroke samples from the local Make Me a Hanzi file to stdout."""
import json, sys
sys.stdout.reconfigure(encoding="utf-8")
target="你好我们都是中国人今天气很不错谢谢再见的了一在有这个上来去看想说吃饭喝水开关门喜欢爱家朋友学习输入法青叶键盘手写识别测试北京上海广州深圳重庆工作生活时间明白大小多少世界快乐安早晚睡觉打字手机电脑"
for obj in map(json.loads, open("upstream/graphics.txt",encoding="utf-8")):
    c=obj["character"]
    if c not in target:continue
    strokes=obj["medians"]
    def emit(mode,mask):
        lines=[]
        for i,s in enumerate(strokes):
            if not i or not mask&(1<<(i-1)):lines.append([])
            for x,y in s:lines[-1].extend([x,920-y])
        print(mode,c,*[",".join(map(str,s)) for s in lines])
    emit("standard",0)
    emit("pairs",sum(1<<i for i in range(0,len(strokes)-1,2)))
    emit("one", -1)
    if c=="好":
        for mask in range(32):emit("hao",mask)
