#!/usr/bin/env python3
import re, json, sys
from pathlib import Path

TEXT = Path('/tmp/exercises-layout.txt')

CHAPTER_RE = re.compile(r'^(绪论|第[一二三四五六七八九十]+章(?:\s+.*)?)$')
SECTION_RE = re.compile(r'^(第[一二三四五六七八九十]+节(?:\s+.*)?)$')
TYPE_LABELS = {
    '单项选择题':'single_choice','单项选择':'single_choice','单选':'single_choice',
    '多项选择题':'multiple_choice','多项选择':'multiple_choice','多选':'multiple_choice',
    '判断题':'true_false','判断对错':'true_false','判断':'true_false',
    '判断并说明理由':'judgment_explain','判断分析':'judgment_explain','辨析题':'judgment_explain','辨析':'judgment_explain',
    '填空题':'fill_blank','填空':'fill_blank','简答题':'short_answer','简答':'short_answer','论述题':'essay','论述':'essay',
}
LABEL_PAT = '|'.join(sorted(TYPE_LABELS, key=len, reverse=True))

def clean(s: str) -> str:
    return s.replace('\f','').strip()

def parse_type_line(s: str):
    """Return (type, rest) if line starts a type heading, else None."""
    s = s.strip()
    m = re.match(rf'^(?:[一二三四五六七八九十]+\s*[、.．]\s*)?({LABEL_PAT})\s*(?:答案)?\s*$', s)
    if m:
        return TYPE_LABELS[m.group(1)], ''
    m = re.match(rf'^(?:[一二三四五六七八九十]+\s*[、.．]\s*)?({LABEL_PAT})\s*(?:答案)?\s*[：:]\s*(.*)$', s)
    if m:
        return TYPE_LABELS[m.group(1)], m.group(2)
    return None

def is_chapter(s: str):
    m = CHAPTER_RE.match(s.strip())
    return m.group(1).strip() if m else None

def is_section(s: str):
    m = SECTION_RE.match(s.strip())
    return m.group(1).strip() if m else None

def smart_join(lines):
    out = ''
    for raw in lines:
        line = raw.strip()
        if not line:
            continue
        if out and re.search(r'[A-Za-z0-9]$', out) and re.match(r'[A-Za-z0-9]', line):
            out += ' '
        elif out and out[-1] in '，。；：、）】》”’' and line[0] in '，。；：、）】》”’':
            pass
        out += line
    out = re.sub(r'[ \t]+', ' ', out)
    return out.strip()

def split_numbered_items(lines):
    items = []
    cur = None
    for raw in lines:
        line = raw.strip()
        if not line:
            continue
        m = re.match(r'^(\d+)\s*[.．、]\s*(.*)$', line)
        if m:
            if cur is not None:
                items.append(cur)
            cur = {'number': int(m.group(1)), 'lines': [m.group(2)]}
        else:
            if cur is not None:
                cur['lines'].append(line)
    if cur is not None:
        items.append(cur)
    return items

def split_choice_options(text):
    # Find option markers A. / B. etc. Only when a marker is at start or preceded by whitespace.
    matches = list(re.finditer(r'(?<![A-Za-z0-9])([A-F])[.．]\s*', text))
    if not matches:
        return text.strip(), []
    stem = text[:matches[0].start()].strip()
    opts = []
    for i, m in enumerate(matches):
        label = m.group(1)
        start = m.end()
        end = matches[i+1].start() if i+1 < len(matches) else len(text)
        opts.append(text[start:end].strip())
    return stem, opts

def extract_numbered_strings(text):
    out = {}
    for m in re.finditer(r'(?<!\d)(\d+)\s*[.．、]\s*([A-Fa-f]+)', text):
        out[int(m.group(1))] = m.group(2).upper()
    return out

def extract_answer_items(lines):
    """Split an answer block into numbered items and join their content."""
    items = split_numbered_items(lines)
    return {it['number']: smart_join(it['lines']) for it in items}

def extract_judgment_answer(item_text):
    # first occurrence of a judgment at start of a sentence or line
    m = re.search(r'(?:^|[\n。；;])[\s]*?(不正确|正确|错误|对|错)', item_text)
    if not m:
        return None
    v = m.group(1)
    if v in ('不正确','错误','错'):
        return '错误'
    return '正确'

def parse_exercises():
    lines = [clean(l) for l in TEXT.read_text(encoding='utf-8').splitlines()]
    units = []
    current_chapter = None
    current_section = None
    current_unit = None
    mode = 'other'
    qblocks = []
    ablocks = []
    cur_block = None

    def start_unit():
        nonlocal current_unit, qblocks, ablocks, cur_block
        name = current_chapter or ''
        if current_section:
            name = f'{name}·{current_section}'
        current_unit = {
            'name': name,
            'chapter': current_chapter,
            'section': current_section,
            'qblocks': [],
            'ablocks': [],
        }
        units.append(current_unit)

    def finalize_block():
        nonlocal cur_block, qblocks, ablocks
        if cur_block is not None:
            if mode == 'question':
                qblocks.append(cur_block)
            elif mode == 'answer':
                ablocks.append(cur_block)
            cur_block = None

    def finalize_unit():
        nonlocal current_unit, qblocks, ablocks
        finalize_block()
        if current_unit is not None:
            current_unit['qblocks'] = qblocks
            current_unit['ablocks'] = ablocks
        qblocks = []
        ablocks = []

    for line in lines:
        ch = is_chapter(line)
        if ch:
            finalize_block(); finalize_unit()
            current_chapter = ch
            current_section = None
            start_unit()
            mode = 'other'
            continue
        sec = is_section(line)
        if sec:
            finalize_block(); finalize_unit()
            current_section = sec
            start_unit()
            mode = 'other'
            continue
        if line == '参考答案':
            finalize_block()
            if current_unit is None:
                start_unit()
            mode = 'answer'
            continue
        t = parse_type_line(line)
        if t:
            finalize_block()
            ttype, rest = t
            if mode == 'other':
                # first type heading after a chapter/section starts questions
                mode = 'question'
            cur_block = {'type': ttype, 'lines': []}
            if rest:
                cur_block['lines'].append(rest)
            continue
        if mode in ('question','answer'):
            if cur_block is not None:
                cur_block['lines'].append(line)
    finalize_block(); finalize_unit()

    # normalize each unit into questions
    result = []
    for u in units:
        qblocks = u['qblocks']
        ablocks = u['ablocks']
        if not qblocks:
            continue
        # map answer blocks by type
        ans_by_type = {}
        for ab in ablocks:
            ans_by_type.setdefault(ab['type'], []).append(ab)
        # resolve ambiguous judgment labels
        q_types = {qb['type'] for qb in qblocks}
        if 'judgment_explain' in q_types and 'true_false' not in q_types:
            if 'true_false' in ans_by_type:
                ans_by_type['judgment_explain'] = ans_by_type.get('judgment_explain', []) + ans_by_type.pop('true_false')
        if 'true_false' in q_types and 'judgment_explain' not in q_types:
            if 'judgment_explain' in ans_by_type:
                ans_by_type['true_false'] = ans_by_type.get('true_false', []) + ans_by_type.pop('judgment_explain')

        questions = []
        for qb in qblocks:
            qtype = qb['type']
            items = split_numbered_items(qb['lines'])
            ablist = ans_by_type.get(qtype, [])
            if not ablist:
                # maybe answer block type label is not matched; leave answers missing
                anstext = ''
            else:
                # combine if multiple blocks (rare)
                anstext = '\n'.join('\n'.join(a['lines']) for a in ablist)
            if qtype in ('single_choice','multiple_choice'):
                amap = extract_numbered_strings(anstext)
            elif qtype in ('true_false','judgment_explain'):
                amap = extract_answer_items(ablist[0]['lines']) if ablist else {}
            else:
                amap = {}
            for ci, it in enumerate(items):
                num = it['number']
                text = smart_join(it['lines'])
                q = {
                    'number': num,
                    'type': qtype,
                }
                if qtype in ('single_choice','multiple_choice'):
                    stem, opts = split_choice_options(text)
                    q['stem'] = stem
                    q['options'] = opts
                    q['answers'] = [amap.get(num, '')] if amap.get(num) else []
                elif qtype == 'true_false':
                    q['stem'] = text
                    q['options'] = ['正确','错误']
                    ans = extract_judgment_answer(amap.get(num, '')) if amap else None
                    q['answers'] = [ans] if ans else []
                    q['explanation'] = amap.get(num, '')
                elif qtype == 'judgment_explain':
                    q['stem'] = text
                    q['options'] = []
                    ref = amap.get(num, '')
                    q['answers'] = [ref] if ref else []
                    q['explanation'] = ''
                else:
                    q['stem'] = text
                    q['options'] = []
                    q['answers'] = []
                questions.append(q)
        # remove empty? keep diagnostic
        u['questions'] = questions
        result.append(u)
    return result

if __name__ == '__main__':
    units = parse_exercises()
    print('units', len(units))
    tot = 0
    missing = []
    for u in units:
        counts = {}
        miss = 0
        for q in u['questions']:
            counts[q['type']] = counts.get(q['type'], 0) + 1
            if not q['answers']:
                miss += 1
                missing.append((u['name'], q['number'], q['type'], q['stem'][:80]))
        tot += len(u['questions'])
        print(f"{u['name']}  total={len(u['questions'])} missing={miss} types={counts}")
    print('TOTAL', tot, 'missing', len(missing))
    for m in missing[:40]:
        print('MISS', m)
    Path('/tmp/exercises_parsed.json').write_text(json.dumps(units, ensure_ascii=False, indent=2), encoding='utf-8')
