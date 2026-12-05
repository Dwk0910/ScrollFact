import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
import { gunzipSync } from 'node:zlib'
const source = await readFile(new URL('../client.ts', import.meta.url), 'utf8')
const js = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
const { createScrollFactClient, prepareUpload, HttpProblem, AnalysisFailed } = await import('data:text/javascript;base64,' + Buffer.from(js).toString('base64'))
const json = (value, status=200, headers={}) => new Response(JSON.stringify(value), {status,headers:{'Content-Type':'application/json',...headers}})

test('upload uses UTF-8 size, exact gzip content and stable idempotency key', async () => {
  const snapshot={snapshotId:'11111111-1111-4111-8111-111111111111',url:'https://example.org',title:'한글',html:'<p>한글 😀</p>'}
  const upload=await prepareUpload(snapshot)
  assert.equal(upload.metadata.htmlBytes,Buffer.byteLength(snapshot.html))
  assert.equal(upload.metadata.mode,'original')
  assert.equal(gunzipSync(Buffer.from(await upload.form.get('document').arrayBuffer())).toString(),snapshot.html)
  assert.equal(JSON.parse(await upload.form.get('metadata').text()).snapshotId,snapshot.snapshotId)
  let count=0
  const api=createScrollFactClient(undefined, async (url,init)=>{
    count++;assert.equal(url,'http://127.0.0.1:8080/v1/analyses')
    assert.equal(init.headers['Idempotency-Key'],snapshot.snapshotId)
    assert.equal(init.headers['Content-Type'],undefined)
    assert.equal(init.body,upload.form)
    return json({analysisId:'id',snapshotId:snapshot.snapshotId,status:'queued'},202)
  })
  await api.create(upload);await api.create(upload);assert.equal(count,2)
})
test('failed job is not treated as HTTP success and result is not fetched',async()=>{
  let calls=0
  const api=createScrollFactClient(undefined,async()=>{calls++;return json({analysisId:'id',status:'failed',error:'실패 이유'})})
  await assert.rejects(api.waitForResult('id'),e=>e instanceof AnalysisFailed&&e.message==='실패 이유')
  assert.equal(calls,1)
})
test('completed job fetches result once and progress callback receives it',async()=>{
  const paths=[],seen=[]
  const api=createScrollFactClient(undefined,async url=>{paths.push(url);return json(url.endsWith('/result')?{kind:'original',schemaVersion:'1.0',analysisId:'id',snapshotId:'snap'}:{analysisId:'id',snapshotId:'snap',status:'completed'})})
  assert.equal((await api.waitForResult('id',{onProgress:j=>seen.push(j.status)})).kind,'original')
  assert.equal(paths.length,2);assert.deepEqual(seen,['completed'])
})
test('HTTP problem retains code and Retry-After without automatic retry',async()=>{
  let calls=0
  const api=createScrollFactClient(undefined,async()=>{calls++;return json({status:429,code:'queue_full',detail:'대기 중'},429,{'Retry-After':'5'})})
  await assert.rejects(api.job('id'),e=>e instanceof HttpProblem&&e.problem.code==='queue_full'&&e.retryAfter==='5')
  assert.equal(calls,1)
})
test('aborting polling does not delete server work',async()=>{
  const c=new AbortController(),methods=[]
  const api=createScrollFactClient(undefined,async(_url,init)=>{methods.push(init.method??'GET');return json({analysisId:'id',status:'running'})})
  await assert.rejects(api.waitForResult('id',{signal:c.signal,onProgress:()=>c.abort()}))
  assert.deepEqual(methods,['GET'])
})
test('explicit delete encodes path and accepts empty 204',async()=>{
  const api=createScrollFactClient(undefined,async(url,init)=>{
    assert.ok(url.endsWith('/a%2Fb'));assert.equal(init.method,'DELETE');return new Response(null,{status:204})
  })
  assert.equal(await api.delete('a/b'),undefined)
})
test('settings preserve omitted key and use current profile field name',async()=>{
  const api=createScrollFactClient(undefined,async(url,init)=>{
    assert.ok(url.endsWith('/configuration'));const body=JSON.parse(init.body)
    assert.equal(body.profileId,'test');assert.equal('apiKey' in body,false);return json({configured:true})
  })
  assert.equal((await api.configure({profileId:'test',provider:'gemini',model:'from-catalog'})).configured,true)
})
test('ReplyGuard is a single synchronous call and false needs no other fields',async()=>{
  const api=createScrollFactClient(undefined,async(url,init)=>{
    assert.ok(url.endsWith('/reply-guard'));assert.equal(JSON.parse(init.body).draft,'내 의견');return json({needed:false})
  })
  assert.deepEqual(await api.replyGuard({draft:'내 의견',style:0,sources:[{id:'c1',kind:'상대 댓글',text:'상대 의견'}],previous:[]}),{needed:false})
})
test('network rejection never creates an automatic duplicate request',async()=>{
  let calls=0;const api=createScrollFactClient(undefined,async()=>{calls++;throw new TypeError('network')})
  await assert.rejects(api.status(),TypeError);assert.equal(calls,1)
})
test('unknown job state and credential-bearing URL are not silently accepted',async()=>{
  const api=createScrollFactClient(undefined,async()=>json({analysisId:'id',status:'new-state'}))
  await assert.rejects(api.waitForResult('id'),/지원하지 않는/)
  assert.throws(()=>createScrollFactClient('https://secret@example.org'),/유효한/)
})

test('wrong job identity is rejected before progress is rendered',async()=>{
  let rendered=false
  const api=createScrollFactClient(undefined,async()=>json({analysisId:'other',status:'running'}))
  await assert.rejects(api.waitForResult('id',{onProgress:()=>{rendered=true}}),/다른 분석/)
  assert.equal(rendered,false)
})
test('completed result must retain the same job and snapshot identities',async()=>{
  const api=createScrollFactClient(undefined,async url=>json(url.endsWith('/result')
    ?{kind:'original',analysisId:'id',snapshotId:'different'}
    :{analysisId:'id',snapshotId:'original',status:'completed'}))
  await assert.rejects(api.waitForResult('id'),/다른 캡처/)
})
test('structured asynchronous failure is preserved without retry or message parsing',async()=>{
  let calls=0
  const failure={code:'provider_failed',httpStatus:502,providerHttpStatus:429,action:'retry_later'}
  const api=createScrollFactClient(undefined,async()=>{calls++;return json({analysisId:'id',status:'failed',error:'임의 안내',failure})})
  await assert.rejects(api.waitForResult('id'),e=>e instanceof AnalysisFailed&&e.job.failure.providerHttpStatus===429&&e.job.failure.action==='retry_later')
  assert.equal(calls,1)
})
