#!/usr/bin/env python3
import json, re
from pathlib import Path

items = json.load(open('/tmp/points_items.json', encoding='utf-8'))

def clean_topic(s):
    s = s.strip()
    s = re.sub(r'[，,；;：:。！？!?\s]+$', '', s)
    s = s.strip('）)】]》')
    return s

def make_question(text):
    text = text.strip()
    # Strip common reporting lead-ins so the real topic is exposed.
    text = re.sub(r'^(?:全会|党的二十大|党的十九大|党的十九届四中全会|全会强调|全会提出|全会指出)[，,：:]\s*', '', text)
    text = re.sub(r'^(?:全会提出|全会强调|全会指出)[，,：:]\s*', '', text)
    # Existing question form
    m = re.match(r'^([^。？?]{4,60}[？?])', text)
    if m:
        return m.group(1)
    # quoted term followed by a definition marker
    m = re.match(r'^([“"][^”"]+[”"][，,]?)\s*(?:就是|是|包括|是指)', text)
    if m:
        term = clean_topic(m.group(1))
        return term + '是什么？'
    # Definitions: X 是指 ...
    idx = text.find('是指')
    if 0 < idx <= 32:
        q = clean_topic(text[:idx]) + '是指什么？'
        if len(q) >= 5: return q
    # X 是 ...
    idx = text.find('是')
    if 0 < idx <= 32:
        prev = text[idx-1] if idx > 0 else ''
        if prev not in '但而可或要既就都也还只总不不必':
            q = clean_topic(text[:idx]) + '是什么？'
            if len(q) >= 5: return q
    # X 转化为 ...
    idx = text.find('转化为')
    if 0 < idx <= 45:
        q = clean_topic(text[:idx]) + '转化为什么？'
        if len(q) >= 5: return q
    # X 成为 ...
    idx = text.find('成为')
    if 0 < idx <= 50:
        q = clean_topic(text[:idx]) + '成为什么？'
        if len(q) >= 5: return q
    # X 具有 ... 意义
    idx = text.find('具有')
    if 0 < idx <= 60 and ('意义' in text or '作用' in text):
        q = clean_topic(text[:idx]) + '具有什么意义？'
        if len(q) >= 5: return q
    # X 包括 ...
    idx = text.find('包括')
    if 0 < idx <= 50:
        q = clean_topic(text[:idx]) + '包括哪些内容？'
        if len(q) >= 5: return q
    # fallback: a recall prompt based on the point
    prefix = re.split(r'[，。；：]', text, maxsplit=1)[0]
    prefix = prefix[:24]
    return f'请简述：“{prefix}……”'

qs = []
for it in items:
    text = it['text']
    qs.append({
        'type':'short_answer',
        'stem': make_question(text),
        'options': [],
        'answers':[text],
        'explanation':'',
        'source_section':it['section'],
        'source_number':it['number'],
    })

print('total', len(qs))
for sec in ['导论','第一章','第五章','第十章','第十七章','第十七章·拓展内容（二十届五中全会）']:
    print('\n==', sec)
    for q in [x for x in qs if x['source_section']==sec][:12]:
        print(q['source_number'], q['stem'])
Path('/tmp/points_questions.json').write_text(json.dumps(qs, ensure_ascii=False, indent=2), encoding='utf-8')
