#!/usr/bin/env python3
import re, json
from pathlib import Path

RAW = Path('/tmp/points-raw.txt').read_text(encoding='utf-8')
lines = RAW.splitlines()

items = []
section = None
current = None
in_title = True

def flush():
    global current
    if current is not None:
        items.append(current)
        current = None

for raw in lines:
    line = raw.replace('\f','').strip()
    if not line:
        continue
    if re.fullmatch(r'第\s*\d+\s*页\s*共\s*30\s*页', line):
        continue
    if re.fullmatch(r'[0-9\s]+', line):
        continue
    if line in ('“习近平新时代中国特色社会主义思想概论”', '期末考试知识点（2026 版）'):
        continue
    m = re.match(r'^(导论|第[一二三四五六七八九十]+章)$', line)
    if m:
        flush()
        section = m.group(1)
        in_title = False
        continue
    if line == '拓展内容':
        flush()
        section = (section or '') + '·拓展内容（二十届五中全会）'
        in_title = False
        continue
    if in_title:
        continue
    m = re.match(r'^(\d+)\s*[.．、]\s*(.*)$', line)
    if m:
        flush()
        current = {'section': section, 'number': int(m.group(1)), 'text': m.group(2)}
    else:
        if current is not None:
            current['text'] += line
flush()

# clean spacing
def clean_text(s):
    s = s.replace('\u3000', ' ')
    s = re.sub(r'[ \t]+', ' ', s)
    # remove spaces around CJK punctuation and between CJK characters
    s = re.sub(r'\s*([，。；：、！？（）《》“”‘’])\s*', r'\1', s)
    s = re.sub(r'(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff])', '', s)
    # common digit-unit spaces (e.g. 20 世纪)
    s = re.sub(r'(?<=\d)\s+(?=[\u4e00-\u9fff])', '', s)
    s = re.sub(r'(?<=[\u4e00-\u9fff])\s+(?=\d)', '', s)
    return s.strip()

for it in items:
    it['text'] = clean_text(it['text'])

from collections import Counter
print('items', len(items))
print('sections', Counter(i['section'] for i in items))
# check numbering continuity per section
bad = []
by = {}
for it in items:
    by.setdefault(it['section'], []).append(it)
for sec, its in by.items():
    nums = [i['number'] for i in its]
    expect = list(range(1, len(nums)+1))
    if nums != expect:
        bad.append((sec, nums[:30], nums[-5:], len(nums)))
print('noncontinuous sections', len(bad))
for x in bad[:20]: print(x)
Path('/tmp/points_items.json').write_text(json.dumps(items, ensure_ascii=False, indent=2), encoding='utf-8')
print('\nfirst items')
for it in items[:5]: print(it)
