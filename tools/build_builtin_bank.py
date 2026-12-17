#!/usr/bin/env python3
import json, re
from pathlib import Path

units = json.load(open('/tmp/exercises_parsed.json', encoding='utf-8'))
points = json.load(open('/tmp/points_questions.json', encoding='utf-8'))

def norm_name(s):
    s = re.sub(r'\s+', ' ', s).strip()
    s = s.replace(' ·', '·').replace('· ', '·')
    return s

exercise_projects = []
for u in units:
    qs = []
    for q in u['questions']:
        qtype = q['type']
        answers = q.get('answers', [])
        explanation = q.get('explanation', '')
        if qtype == 'true_false':
            mapped = []
            for a in answers:
                if a == '正确': mapped = ['A']
                elif a == '错误': mapped = ['B']
            answers = mapped or []
        if qtype == 'multiple_choice' and len(answers) == 1 and answers[0]:
            answers = list(answers[0])
        qs.append({
            'type': qtype,
            'stem': q['stem'].strip(),
            'options': q.get('options', []),
            'answers': answers,
            'explanation': explanation.strip(),
        })
    exercise_projects.append({'name': norm_name(u['name']), 'questions': qs})

# group knowledge point questions by their source section, preserving order
point_projects = []
by_section = {}
for q in points:
    sec = q['source_section']
    by_section.setdefault(sec, []).append({
        'type': q['type'],
        'stem': q['stem'],
        'options': q['options'],
        'answers': q['answers'],
        'explanation': q.get('explanation', ''),
    })

# natural order: 导论, 第一章..第十七章, 第十七章·拓展内容
def point_order(name):
    if name == '导论':
        return (0, 0)
    m = re.match(r'第([一二三四五六七八九十]+)章', name)
    nums = {'一':1,'二':2,'三':3,'四':4,'五':5,'六':6,'七':7,'八':8,'九':9,'十':10,
            '十一':11,'十二':12,'十三':13,'十四':14,'十五':15,'十六':16,'十七':17}
    n = nums.get(m.group(1)) if m else 999
    return (1, n) if '拓展内容' not in name else (2, n)

for sec in sorted(by_section, key=point_order):
    point_projects.append({'name': sec, 'questions': by_section[sec]})

bank = {
    'version': 1,
    'subjects': [
        {'name': '思想道德与法治', 'projects': exercise_projects},
        {'name': '习近平新时代中国特色社会主义思想概论', 'projects': point_projects},
    ],
}
out = Path('app/src/main/assets/builtin_bank.json')
out.write_text(json.dumps(bank, ensure_ascii=False, separators=(',', ':')), encoding='utf-8')
print('wrote', out, out.stat().st_size, 'bytes')
print('exercise projects', len(exercise_projects), 'questions', sum(len(p['questions']) for p in exercise_projects))
print('points projects', len(point_projects), 'questions', sum(len(p['questions']) for p in point_projects))
for s in bank['subjects']:
    print(s['name'], 'projects', len(s['projects']))
    for p in s['projects']:
        print('  ', p['name'], len(p['questions']))
