"""Inspect the new UI on the throwaway Android 9 emulator without touching any car controls."""
import re
import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(['adb', *args], timeout=18)

def tap(label):
    for _ in range(2):
        adb('shell', 'uiautomator', 'dump', '/sdcard/window.xml')
        root = ET.fromstring(adb('exec-out','cat','/sdcard/window.xml'))
        for node in root.iter('node'):
            a = node.attrib
            if a['package'] == 'com.arabaos.launcher' and label in (a['text'].strip(), a['content-desc'].strip()):
                x,y,r,b = map(int,re.findall(r'\d+', a['bounds']))
                adb('shell','input','tap',str((x+r)//2),str((y+b)//2))
                time.sleep(2)
                return True
    print('Not visible:',label)
    return False

def shot(name):
    with open(name+'.png','wb') as f:
        f.write(adb('exec-out','screencap','-p'))

if tap('Ayarlar'):
    shot('settings')
    if tap('Batarya raporu'):
        shot('battery')
        adb('shell','input','keyevent','4')
