#!/usr/bin/env python3
"""Makes app/src/main/assets/words.dict, everything the app looks things up in:  python3 tools/make_words.py
It downloads three packages, checks that they are the ones named below, and packs them. To use newer words, change the
address and the checksum. Nothing in the packages is run. The layout of the file is described in Dict.kt, which reads it."""
import base64, hashlib, io, json, lzma, math, re, sqlite3, struct, sys, tarfile, tempfile, unicodedata, urllib.request, zlib
from collections import defaultdict
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
# JMdict (words) and KANJIDIC2 (the 2,999 commonest kanji), then how common each word is, then KANJIDIC2 again for rarer kanji.
JISHO = ('https://registry.npmjs.org/@johnmorrisdotca/jisho/-/jisho-2.14.0.tgz', 'sha512', 'a414266a1dd76c1d63359253f0a88c421f1a61ab5e2a28464d66d34d72b01ec302eb5324f0c1840d7549a83f6ff9ebbead1e26a282a714038d46331ab2659c68')
LANGLE = ('https://registry.npmjs.org/@langle/ja/-/ja-2026.1225.0.tgz', 'sha512', '22c82807f4e3de66385bec0a87f5d9fdee09ab77ab95818350109137e24235d745a60cd8d0763e9f0d5cafef6aa88879dae24e551747d5616a1f8946060e754c')
JAMDICT = ('https://files.pythonhosted.org/packages/97/a5/075928aed2b3b70459fc1db396397dfa6714d266c143c51af9b648551a4e/jamdict_data-1.5.tar.gz', 'sha256', 'a4247dd9bb3148ab17c1b32fc56d7a7f1c35293b0d6ff2838c811f896d13f415')

def fetch(what):
    url, kind, want = what
    keep = Path(tempfile.gettempdir()) / 'cli-dictionary-words'; keep.mkdir(exist_ok=True)
    f = keep / url.rsplit('/', 1)[1]
    data = f.read_bytes() if f.exists() else urllib.request.urlopen(url, timeout=300).read()
    if hashlib.new(kind, data).hexdigest() != want: sys.exit(f'{url} is not the file it should be')
    f.write_bytes(data)
    return tarfile.open(fileobj=io.BytesIO(data), mode='r:gz')
def text(tar, name): return tar.extractfile('package/' + name).read().decode()
def rows(js):
    """The strings of the first list in a data file. They are written as JSON."""
    a = js.index('rows: [') + 7
    return json.loads('[' + js[a:js.index('\n    ]', a)].rstrip().rstrip(',') + ']')

def plain(s):
    """One way of writing for everything that can be looked up. Dict.plain in the app does the same."""
    s = unicodedata.normalize('NFKC', s).lower()
    return ''.join(chr(ord(c) - 0x60) if 'ァ' <= c <= 'ヶ' else c for c in s if c not in ' ・-=’\'.')
def words_in(s):
    s = ''.join(c for c in unicodedata.normalize('NFKD', s.lower()) if not unicodedata.combining(c)).replace("'", '').replace('’', '')
    return re.findall(r'[a-z0-9]+', s)
STOP = set('a an the to of in on at for by or and with from as is be it its that this etc esp eg ie not no into one ones oneself someone something used usu often sth sb who which'.split())
MARK = lambda c: 0xe001 <= ord(c) <= 0xe007

def varint(n):
    out = bytearray()
    while n > 127: out.append(n & 127 | 128); n >>= 7
    out.append(n); return bytes(out)

def index(entries):
    """key -> [(entry, quality)], in blocks of 16 keys. Each key leaves out what it shares with the one before it."""
    keys = sorted((k.encode(), v) for k, v in entries.items()); starts = []; body = bytearray()
    for n, (k, v) in enumerate(keys):
        if n % 16 == 0: starts.append(len(body)); before = b''
        same = 0
        while same < min(len(k), len(before), 255) and k[same] == before[same]: same += 1
        posts = bytearray(); last = 0
        for e, q in sorted(v.items()): posts += varint((e - last) << 2 | q); last = e
        body += varint(same) + varint(len(k) - same) + k[same:] + varint(len(posts)) + posts; before = k
    return struct.pack('>ii', len(keys), len(starts)) + b''.join(struct.pack('>i', s) for s in starts) + bytes(body)

def main():
    jisho = fetch(JISHO); names = [n[8:] for n in jisho.getnames()]
    def piece(kind): return [l for n in sorted(names) if re.fullmatch(rf'dist/data/words/{kind}\d+\.data\.js', n) for l in rows(text(jisho, n))]
    # An entry that the package's own safe mode cuts short is there twice. The whole one counts.
    entries = {l.split('\t', 1)[0]: l.split('\t', 1)[1] for l in piece('e') + piece('xe')}
    release = re.search(r'release: "([\d-]+)"', text(jisho, 'dist/data/words/entry-manifest.data.js'))[1]

    # How common a word is: its place in Langle's list, with JMdict's own marks for common words as a second opinion.
    common = defaultdict(set)
    for l in piece('r') + piece('xr'):
        f = l.split('\t')[2].split('^')[0]
        if '#' in f: common[f.split('#')[1].rjust(5, '0')] |= set(f.split('#')[0])
    langle = fetch(LANGLE); place = {}
    seen = {}
    for n in langle.getnames():
        if re.search(r'entries/dict-\d+\.json$', n):
            for w, v in json.load(langle.extractfile(n)).items(): seen[w] = v[4]
    for n, w in enumerate(json.loads(text(langle, 'freq.json')), 1):
        if w in seen: place.setdefault(seen[w], n)
    def rank(key):
        flags = common.get(key, set()); at = place.get(int(key, 36))
        if at is None: at = 30000 if 'C' in flags else 200000
        elif 'C' not in flags: at *= 3
        if 'i' in flags: at /= 2
        return at, int(key, 36)
    order = sorted(entries, key=rank)
    print(f'{len(order)} entries of {release}, {sum(int(k, 36) in place for k in order)} with a place')

    keys = defaultdict(dict); english = defaultdict(dict); han = defaultdict(dict)
    def put(d, k, e, q):
        if k and q < d[k].get(e, 9): d[k][e] = q
    lines = []
    for e, key in enumerate(order):
        forms, readings, *senses = entries[key].split('\t')
        kana = any('uk' in s.split('¦')[1].split(',') for s in senses[:1])
        for kind, l in (('form', forms), ('reading', readings)):
            for n, f in enumerate(l.split('|') if l else []):
                t, marks = (f.split('~') + [''])[:2]; marks = set(marks.split(','))
                # 0 the usual way to write it, 1 another way, 2 rare, 3 wrong or only for searching
                q = 3 if marks & {'sK', 'sk', 'iK', 'ik'} else 2 if marks & {'rK', 'rk', 'oK', 'ok', 'io'} else 1 if n else 0
                put(keys, plain(t), e, q)
                if kind == 'form' and q < 3:
                    for c in t:
                        if '\u3400' <= c <= '\u9fff' or c == '々' or ord(c) > 0x1ffff: put(han, c, e, min(q, 1))
        for n, s in enumerate(senses):
            for g in s.split('¦')[2:]:
                if MARK(g[0]) if g else True: continue
                g = re.sub(r'\([^)]*\)', ' ', g.lstrip('\ue010\ue011\ue012\ue013')); w = words_in(g)
                while len(w) > 1 and w[0] in ('to', 'a', 'an', 'the', 'be'): w = w[1:]
                for t in w:
                    if len(w) == 1: put(english, t, e, 0 if n == 0 else 1)
                    elif t not in STOP: put(english, t, e, 2 if n == 0 else 3)
        lines.append(('C' if 'C' in common.get(key, ()) else '') + str(int(key, 36)) + '\t' + entries[key])
    for v in han.values():
        for e in sorted(v)[400:]: del v[e]

    k = re.search(r'rows: (\[.*\]),?\s*\};', text(jisho, 'dist/data/kanji.data.js'), re.S)[1]
    kanji = {}
    for c, strokes, grade, jlpt, freq, on, kun, means, _ in json.loads(k): kanji[c] = [c, strokes, grade or '', jlpt, freq or '', ','.join(on), ','.join(kun), '; '.join(means)]
    with tempfile.NamedTemporaryFile() as f:
        f.write(lzma.decompress(fetch(JAMDICT).extractfile('jamdict_data-1.5/jamdict_data/jamdict.db.xz').read())); f.flush()
        db = sqlite3.connect(f.name)
        got = defaultdict(lambda: ([], [], []))
        for c, t, v in db.execute("select g.cid, r.r_type, r.value from reading r join rm_group g on g.ID = r.gid where r.r_type in ('ja_on', 'ja_kun') order by r.rowid"): got[c][t == 'ja_kun'].append(v)
        for c, v in db.execute("select g.cid, m.value from meaning m join rm_group g on g.ID = m.gid where m.m_lang in ('', 'en') order by m.rowid"): got[c][2].append(v)
        for i, c, strokes, freq in db.execute('select ID, literal, stroke_count, freq from character'):
            on, kun, means = got[i]
            if c not in kanji and (on or kun or means): kanji[c] = [c, strokes, '', '', freq or '', ','.join(on), ','.join(kun), '; '.join(means)]
    print(f'{len(kanji)} kanji, {len(keys)} ways to write, {len(english)} English words')

    pack = lambda s: (lambda z: z.compress(s) + z.flush())(zlib.compressobj(9, zlib.DEFLATED, -15))
    blocks = [pack('\n'.join(lines[i:i + 64]).encode()) for i in range(0, len(lines), 64)]
    at = [0]
    for b in blocks: at.append(at[-1] + len(b))
    whole = '\n'.join('\t'.join(map(str, r)) for r in sorted(kanji.values(), key=lambda r: r[0])).encode()
    parts = [release.encode(), struct.pack('>i', len(lines)) + b''.join(struct.pack('>i', a) for a in at) + b''.join(blocks), index(keys), index(english), index(han), struct.pack('>i', len(whole)) + pack(whole)]
    head = b'CLID' + struct.pack('>i', 1); start = len(head) + 4 * (len(parts) + 1); out = head
    for p in parts: out += struct.pack('>i', start); start += len(p)
    out += struct.pack('>i', start) + b''.join(parts)
    f = HERE / 'app/src/main/assets/words.dict'; f.write_bytes(out)
    print(f'{f.name}: {len(out) / 1e6:.1f} MB', [f'{len(p) / 1e6:.1f}' for p in parts])

if __name__ == '__main__': main()
