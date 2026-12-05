"""Offline comparison of docs/examples against current Java HTTP declarations."""
import json, re, subprocess, tempfile
from pathlib import Path
here = Path(__file__).resolve().parents[1]
repo = here.parents[2]
java = repo / 'backend/ScrollFact/src/main/java/org/onamhs/scrollfact/analysis'
actual = set()
for file in java.glob('*Controller.java'):
    text = file.read_text()
    base = re.search(r'@RequestMapping\("([^"]+)"\)', text)
    if not base: continue
    for match in re.finditer(r'@(Get|Post|Delete|Put|Patch)Mapping(?:\(([^\n]*)\))?', text):
        arguments = match.group(2) or ''
        path = re.match(r'\s*(?:value\s*=\s*)?"([^"]+)"', arguments)
        actual.add((match.group(1).upper(), base[1] + (path[1] if path else '')))
listed = {(e['method'], e['path']) for e in json.loads((here/'endpoints.json').read_text())['endpoints']}
assert actual == listed, {'missing': sorted(actual-listed), 'invented': sorted(listed-actual)}

def fields(file, record):
    text=(java/file).read_text()
    match=re.search(r'\brecord\s+'+record+r'\s*\((.*?)\)\s*\{',text,re.S)
    assert match, (file,record)
    parts=[]; start=0; depth=0
    for i,c in enumerate(match[1]):
        if c=='<':depth+=1
        elif c=='>':depth-=1
        elif c==',' and depth==0:parts.append(match[1][start:i]);start=i+1
    parts.append(match[1][start:])
    return {part.strip().split()[-1] for part in parts}

specs={'reader':('ReaderModels.java','Result','ReaderResult'),
       'narrative':('ReadingNarrative.java','Result','NarrativeResult'),
       'perspectives':('ReaderModels.java','PerspectiveResult','PerspectivesResult'),
       'perspectives-empty':('ReaderModels.java','PerspectiveResult','PerspectivesResult'),
       'original':('OriginalContentAnalysis.java','Result','CombinedOriginalResult'),
       'original-empty':('OriginalContentAnalysis.java','Result','CombinedOriginalResult')}
lines=['import type { JobView, '+', '.join(sorted({v[2] for v in specs.values()}))+' } from '+json.dumps(str(here/'current-api.js'))+';']
for index,(name,(file,record,typ)) in enumerate(specs.items()):
    obj=json.loads((here/'examples'/f'{name}.json').read_text())
    assert set(obj)==fields(file,record),(name,set(obj)^fields(file,record))
    sources={p['id']:p['text'] for p in obj.get('passages',[])+obj.get('comments',[])}
    for unit in obj.get('readingUnits',[]):
        assert set(unit['sourceIds']) <= set(sources)
        for para in unit['paragraphs']:assert set(para['sourceIds']) <= set(unit['sourceIds'])
    for group in obj.get('perspectives',[]):
        for entry in group['entries']:assert entry['quote'] in sources[entry['blockId']]
    for block in obj.get('sourceBlocks',obj.get('blocks',[])):
        if block['id'] in sources:
            for check in block['checks']:assert check['quote'] in sources[block['id']]
    if name.startswith('original'):
        assert obj['inputTokens']==sum(s['inputTokens'] for s in obj['stages'])
        assert obj['outputTokens']==sum(s['outputTokens'] for s in obj['stages'])
    lines.append('const example'+str(index)+' = '+json.dumps(obj,ensure_ascii=False)+' satisfies '+typ+';')
failed=json.loads((here/'examples/job-failed.json').read_text())
assert set(failed['failure'])==fields('JobFailure.java','JobFailure')
lines.append('const failedJob = '+json.dumps(failed,ensure_ascii=False)+' satisfies JobView;')
with tempfile.TemporaryDirectory(prefix='scrollfact-api-types-') as tmp:
    test=Path(tmp)/'examples.ts';test.write_text('\n'.join(lines))
    subprocess.run([str(repo/'frontend/node_modules/.bin/tsc'),'--ignoreConfig','--noEmit','--strict','--skipLibCheck','--target','ES2022','--module','ESNext','--moduleResolution','bundler',str(test),str(here/'client.ts')],check=True)
print(json.dumps({'endpoints':len(actual),'resultExamples':len(specs),'dtoFields':'match','references':'pass','typescript':'pass','apiCalls':0}))
