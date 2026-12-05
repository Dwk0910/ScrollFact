import json,os,time,urllib.request,urllib.error,sys
from pathlib import Path
sys.path.insert(0,str(Path.cwd()/'scripts/research'))
from context_observations import restore,digest
out=Path('docs/research/context-observation-pilot-b443-2026-12-04')
key=os.environ['GROQ_API_KEY']
plan=json.loads((out/'plan.json').read_text()); cases=json.loads((out/'cases.json').read_text())
assert len(cases)==plan['maximumHttpCalls']==2
schema=json.loads((out/'schema.json').read_text());prompt=(out/'prompt.txt').read_text()
for case in cases:
 path=out/(case['id']+'-run.json')
 if path.exists(): raise RuntimeError('Existing attempt; refuse duplicate call')
 payload={'model':plan['model'],'reasoning_effort':plan['reasoning_effort'],'max_completion_tokens':plan['max_completion_tokens'],
 'messages':[{'role':'system','content':prompt},{'role':'user','content':json.dumps(case['request'],ensure_ascii=False)}],
 'response_format':{'type':'json_schema','json_schema':{'name':'context_observations','strict':True,'schema':schema}}}
 (out/(case['id']+'-request.json')).write_text(json.dumps(payload,ensure_ascii=False,indent=2)+'\n')
 record={'id':case['id'],'snapshotDigest':case['snapshotDigest'],'status':'attempting','model':plan['model'],'startedAt':time.time(),'httpCalls':1}
 path.write_text(json.dumps(record,indent=2))
 start=time.monotonic()
 request=urllib.request.Request('https://api.groq.com/openai/v1/chat/completions',data=json.dumps(payload).encode(),headers={'Authorization':'Bearer '+key,'Content-Type':'application/json'})
 try:
  with urllib.request.urlopen(request,timeout=90) as response:
   record['http']=response.status; envelope=json.load(response)
  usage=envelope.get('usage',{});record['usage']={k:usage[k] for k in ['prompt_tokens','completion_tokens','total_tokens'] if isinstance(usage.get(k),int)}
  reasoning=usage.get('completion_tokens_details',{}).get('reasoning_tokens')
  if isinstance(reasoning,int):record['usage']['reasoning_tokens_included_in_completion']=reasoning
  choice=envelope['choices'][0];record['finishReason']=choice.get('finish_reason')
  if choice.get('finish_reason')!='stop': raise ValueError('Incomplete response')
  def strict_pairs(pairs):
   result={}
   for k,v in pairs:
    if k in result:raise ValueError('Duplicate JSON key')
    result[k]=v
   return result
  result=json.loads(choice['message']['content'],object_pairs_hook=strict_pairs)
  # Store only final answers; no raw envelopes or reasoning text.
  record['output']=result
  restored=restore(result,case['request'],case['snapshotDigest'])
  record['status']='completed'
  (out/(case['id']+'-restored.json')).write_text(json.dumps(restored,ensure_ascii=False,indent=2)+'\n')
 except urllib.error.HTTPError as e:
  record['status']='failed';record['http']=e.code
  try:
   code=json.loads(e.read()).get('error',{}).get('code')
   if code in ['json_validate_failed','rate_limit_exceeded','invalid_api_key','model_not_found','context_length_exceeded']:record['providerCode']=code
  except Exception:pass
 except Exception as e:
  record['status']='failed';record['errorType']=type(e).__name__
 finally:
  record['elapsedMs']=round((time.monotonic()-start)*1000)
  path.write_text(json.dumps(record,ensure_ascii=False,indent=2)+'\n')
  print(json.dumps({k:record.get(k) for k in ['id','status','http','elapsedMs','providerCode']},ensure_ascii=False),flush=True)
 if record['status']!='completed':break
