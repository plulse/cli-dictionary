#!/usr/bin/env python3
"""Uses the app on a virtual phone the way a person would:  python3 phone/test.py <apk>
It covers what the other tests can't, because it needs a real Android: the keyboard, the back gesture, the menu of
selected text, and how quick it is. Pictures go to phone/shots."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
from pathlib import Path

APP = 'local.clidictionary'
ADB = os.path.join(os.environ['ANDROID_HOME'], 'platform-tools', 'adb')
SHOTS = Path(__file__).parent / 'shots'

def adb(*a, ok=True):
    r = subprocess.run([ADB, *a], capture_output=True, text=True, timeout=120)
    if ok and r.returncode: raise AssertionError(f'{a}: {r.stdout}{r.stderr}')
    return r.stdout
def sh(c, ok=True): return adb('shell', c, ok=ok)
def screen():
    """Everything in the app on the screen, as (text, x, y)."""
    for _ in range(5):
        x = adb('exec-out', 'uiautomator dump /dev/tty', ok=False)
        if '</hierarchy>' in x: break
        time.sleep(1)
    else: return []
    out = []
    for n in ET.fromstring(x[x.index('<?xml'):x.index('</hierarchy>') + 12]).iter('node'):
        a, b, c, d = map(int, re.findall(r'-?\d+', n.get('bounds')))
        for t in {n.get('text'), n.get('hint')}:
            if t: out.append((t, (a + c) // 2, (b + d) // 2))
    return out
def see(t, seconds=20):
    end = time.time() + seconds
    while True:
        now = screen()
        for n in now:
            if t in n[0]: return n
        if time.time() > end: raise AssertionError(f'"{t}" was not shown. On the screen: {[n[0] for n in now]}')
        time.sleep(1)
def tap(t): _, x, y = see(t); sh(f'input tap {x} {y}'); time.sleep(.7)
def shot(name):
    SHOTS.mkdir(exist_ok=True)
    # From outside the phone, because its own screencap crashes on emulator 37.3.
    adb('emu', 'screenrecord', 'screenshot', str((SHOTS / f'{name}.png').absolute()), ok=False)
def keyboard(): return 'mInputShown=true' in sh('dumpsys input_method', ok=False)

def install(apk):
    """it installs, opens and shows the keyboard"""
    adb('install', '-r', apk)
    sh('settings put secure show_ime_with_hard_keyboard 1; settings put system screen_off_timeout 600000; settings put secure immersive_mode_confirmations confirmed')
    print('   ', *re.findall(r'TotalTime: \d+', sh(f'am start -W -n {APP}/.Main')), 'ms to open'); see('Words you look at')
    end = time.time() + 20
    while not keyboard():
        if time.time() > end: raise AssertionError('the keyboard did not open')
        time.sleep(1)
    shot('open')

def typing():
    """typing finds words"""
    sh('input text steel'); see('はがね'); shot('steel')

def pages():
    """a word, its kanji, and back again with Android's own back"""
    tap('こうてつ'); see('[ copy reading ]'); assert not keyboard(), 'the keyboard is still open'; shot('word')
    tap('iron'); see('strokes'); shot('kanji')
    sh('input keyevent 4'); see('[ copy reading ]'); sh('input keyevent 4'); see('はがね'); sh('input keyevent 4'); see('[ forget these ]'); see('こうてつ'); shot('recent')

def menu():
    """CLI dictionary in the menu of selected text"""
    assert f'{APP}/.Pop' in sh('cmd package query-activities --brief -a android.intent.action.PROCESS_TEXT -t text/plain'), 'it is not in the menu'
    sh(f"am start -a android.intent.action.PROCESS_TEXT -t text/plain -n {APP}/.Pop --es android.intent.extra.PROCESS_TEXT '昨日は雨が降っていた'")
    see('yesterday'); shot('menu'); tap('あめがふる'); see('[ copy reading ]'); shot('from-menu')

def other_app():
    """another app can open a word"""
    sh(f"am start -a android.intent.action.SEARCH -n {APP}/.Main --es query '食べなかった'"); see('(not, past)')

def rotate():
    """it keeps its place when the screen changes size"""
    tap('たべる'); see('to live on'); sh('wm size 1080x1200'); time.sleep(2); see('to eat'); see('[ copy ]'); shot('small'); sh('wm size reset'); time.sleep(2); see('to live on')

def leave():
    """back leaves the app when nothing is open"""
    # Last, because emulator 37.3 crashes when Android saves a picture of an app that is left. That is the emulator's
    # fault and not the app's, and Android starts again by itself.
    for _ in range(6):
        sh('input keyevent 4', ok=False); time.sleep(2); top = sh('dumpsys activity activities | grep -m1 topResumedActivity', ok=False)
        if APP not in top: return
    raise AssertionError(f'back does not leave the app: {top}')

def main(apk):
    failed = []
    for f in [install, typing, pages, other_app, rotate, menu, leave]:
        start = time.time()
        try: f(*([apk] if f is install else [])); print(f'[x] {f.__doc__}, {time.time() - start:.0f} s', flush=True)
        except Exception as e:
            failed.append(f.__doc__); shot(f'failed-{len(failed)}'); print(f'[ ] {f.__doc__}\n    {str(e)[:1500]}', flush=True)
    crash = sh(f'logcat -b crash -d | grep -A12 {APP}', ok=False)
    if crash: failed.append('no crashes'); print(crash[:4000])
    if failed:
        print('--- crashes'); print(sh('logcat -b crash -d | tail -45', ok=False)[-12000:])
        print('--- system'); print(sh('logcat -b system,main -d | grep -E "FATAL EXCEPTION IN SYSTEM|WATCHDOG|GOODBYE|Fatal signal|Exit zygote|clidictionary" | grep -v adbd | tail -60', ok=False)[-12000:])
        sys.exit(f'{len(failed)} did not work.')
    print('All of it works. Pictures:', *(f'{f.name} {f.stat().st_size // 1024} KB' for f in sorted(SHOTS.glob('*.png'))))

if __name__ == '__main__': main(sys.argv[1])
