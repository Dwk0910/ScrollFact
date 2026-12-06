import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { stripTypeScriptTypes } from 'node:module'
import { randomBytes } from 'node:crypto'
import { gunzipSync } from 'node:zlib'
import vm from 'node:vm'
import test from 'node:test'

const source = (path) =>
  readFileSync(new URL(`../src/${path}`, import.meta.url), 'utf8')
const main = source('sidepanel/main.tsx')
const start = main.indexOf('window.SCROLLFACT_MOCK_RESPONSE =')
const fixtureContext = vm.createContext({ window: {} })
vm.runInContext(
  main.slice(start, main.indexOf('\n}\n', start) + 3),
  fixtureContext,
)
const fixture = structuredClone(fixtureContext.window.SCROLLFACT_MOCK_RESPONSE)
const snapshot = {
  snapshotId: fixture.snapshotId,
  url: fixture.document.url,
  title: '한글 원문',
  html: '<html><body><p>한글 & "원문"</p></body></html>'.repeat(1000),
}
const queued = {
  analysisId: fixture.analysisId,
  snapshotId: snapshot.snapshotId,
  status: 'queued',
  phase: 'queued',
}
const completed = { ...queued, status: 'completed' }
const response = (body, status = 200) =>
  new Response(JSON.stringify(body), { status })
function setup(fetch) {
  const context = vm.createContext({
    URL,
    Blob,
    Response,
    FormData,
    CompressionStream,
    AbortSignal,
    AbortController,
    DOMException,
    TypeError,
    setTimeout: (fn, ms) => setTimeout(fn, [750, 1000, 2000].includes(ms) ? 1 : ms),
    clearTimeout,
    fetch,
    TextDecoder,
  })
  vm.runInContext(
    stripTypeScriptTypes(source('types/index.ts').replaceAll('export ', '')) +
      '\n' + stripTypeScriptTypes(source('api/events.ts').replaceAll('export ', '')) + '\n' +
      stripTypeScriptTypes(
        source('api/analyze.ts')
          .replace(/^import[\s\S]*?from '\.\.\/types'\n/, '')
          .replaceAll('export ', ''),
      ),
    context,
  )
  return context
}

test('uploads exact UTF-8 HTML as gzip multipart; polls actual progress and final result', async () => {
  const calls = [],
    progress = []
  const api = setup(async (url, init) => {
    calls.push({ url, init })
    if (init.method === 'POST') {
      const req = new Request(url, init)
      assert.match(
        req.headers.get('content-type'),
        /^multipart\/form-data; boundary=/,
      )
      assert.equal(req.headers.get('idempotency-key'), snapshot.snapshotId)
      const form = await req.formData()
      const meta = JSON.parse(await form.get('metadata').text())
      assert.equal(meta.htmlBytes, Buffer.byteLength(snapshot.html))
      assert.equal(meta.encoding, 'gzip')
      const binary = Buffer.from(await form.get('document').arrayBuffer())
      assert.equal(gunzipSync(binary).toString('utf8'), snapshot.html)
      assert.ok(binary.length < meta.htmlBytes)
      return response(queued, 202)
    }
    if (url.endsWith('/result')) return response(fixture)
    return calls.length === 2
      ? response({
          ...queued,
          status: 'running',
          phase: 'checking_sources',
          sources: { completed: 2, total: 5, failed: 1 },
        })
      : response(completed)
  })
  const result = await api.createApiAnalyzer('https://api.example.test/')(
    snapshot,
    new AbortController().signal,
    (p) => progress.push(p),
  )
  assert.equal(result.overview.score, fixture.overview.score)
  assert.deepEqual(
    progress.map((p) => p.phase),
    ['compressing', 'uploading', 'queued', 'checking_sources'],
  )
  assert.equal(progress.at(-1).sources.completed, 2)
  assert.equal(
    calls[1].url,
    `https://api.example.test/v1/analyses/${fixture.analysisId}`,
  )
  assert.equal(calls.length, 4)
  assert.ok(calls[3].url.endsWith('/result'))
})

test('cancelling a known job stops polling and requests server cancellation', async () => {
  const controller = new AbortController(),
    methods = []
  const api = setup(async (_url, init) => {
    methods.push(init.method ?? 'GET')
    if (init.method === 'DELETE') {
      assert.equal(init.signal.aborted, false)
      return new Response(null, { status: 204 })
    }
    return response(queued, 202)
  })
  await assert.rejects(
    api.createApiAnalyzer('https://api.example.test')(
      snapshot,
      controller.signal,
      (p) => {
        if (p.phase === 'queued') controller.abort()
      },
    ),
    { name: 'AbortError' },
  )
  assert.deepEqual(methods, ['POST', 'DELETE'])
})

test('rejects oversize input before uploading, including compressed limit', async () => {
  const api = setup(() => {
    throw new Error('must not upload')
  })
  const analyze = api.createApiAnalyzer('https://api.example.test')
  await assert.rejects(
    analyze(
      { ...snapshot, html: 'a'.repeat(20 * 1024 * 1024 + 1) },
      new AbortController().signal,
    ),
    /20 MiB/,
  )
  await assert.rejects(
    analyze(
      { ...snapshot, html: randomBytes(6 * 1024 * 1024).toString('base64') },
      new AbortController().signal,
    ),
    /5 MiB/,
  )
})

test('rejects invalid source counts, wrong identities, legacy responses and server errors', async () => {
  const api = setup(() => response(queued))
  for (const sources of [
    { completed: -1, total: 4, failed: 0 },
    { completed: 5, total: 4, failed: 0 },
    { completed: 1, total: null, failed: 2 },
  ]) {
    assert.equal(api.isAnalysisJob({ ...queued, sources }), false)
  }
  assert.equal(
    api.isAnalysisJob({
      ...queued,
      sources: { completed: 2, total: null, failed: 0 },
    }),
    true,
  )
  for (const [body, status, error] of [
    [{ ...queued, snapshotId: 'wrong' }, 202, /다른 페이지/],
    [fixture, 200, /비동기/],
    [{ detail: '서버가 바쁩니다' }, 503, /서버가 바쁩니다/],
    [{ detail: '크기 초과' }, 413, /크기 초과/],
  ]) {
    const client = setup(() => response(body, status))
    await assert.rejects(
      client.createApiAnalyzer('https://api.example.test')(
        snapshot,
        new AbortController().signal,
      ),
      error,
    )
  }
})

test('a failed job ends with server error, without another cancellation or poll', async () => {
  let calls = 0
  const api = setup(() => {
    calls++
    return calls === 1
      ? response(queued, 202)
      : response({ ...queued, status: 'failed', error: '출처 확인 실패' })
  })
  await assert.rejects(
    api.createApiAnalyzer('https://api.example.test')(
      snapshot,
      new AbortController().signal,
    ),
    /출처 확인 실패/,
  )
  assert.equal(calls, 2)
})

test('rejects a result from a different snapshot without deleting a completed job', async () => {
  const methods = []
  const api = setup((url, init) => {
    methods.push(init.method ?? 'GET')
    return url.endsWith('/result')
      ? response({ ...fixture, snapshotId: 'wrong-snapshot' })
      : response(completed, init.method === 'POST' ? 202 : 200)
  })
  await assert.rejects(
    api.createApiAnalyzer('https://api.example.test')(
      snapshot,
      new AbortController().signal,
    ),
    /다른 페이지/,
  )
  assert.deepEqual(methods, ['POST', 'GET'])
})


test('diagnostic mode uses the same upload and polling flow without accepting AI results', async () => {
  const diagnostic = { schemaVersion: '1.0', kind: 'diagnostic', analysisId: fixture.analysisId,
    snapshotId: snapshot.snapshotId, document: fixture.document, htmlBytes: Buffer.byteLength(snapshot.html),
    passages: [{ id: 'p1', selector: 'p', text: '원문' }],
    sources: [{ url: 'https://example.com/', title: '', textCharacters: 0, failure: '연결 실패' }] }
  let returned = diagnostic
  const api = setup(async (url, init) => {
    if (init.method === 'POST') {
      assert.equal(JSON.parse(await init.body.get('metadata').text()).mode, 'diagnostic')
      return response(queued, 202)
    }
    return response(url.endsWith('/result') ? returned : completed)
  })
  const run = api.createDiagnosticAnalyzer('https://api.example.test')
  const result = await run(snapshot, new AbortController().signal)
  assert.equal(result.kind, 'diagnostic')
  assert.equal(result.sources[0].failure, '연결 실패')
  assert.equal(result.overview, undefined)
  returned = fixture
  await assert.rejects(run(snapshot, new AbortController().signal), /형식/)
})

test('reader mode validates source-bound blocks and perspective quotes', async () => {
  const result = {
    schemaVersion: '2.0', kind: 'reader', analysisId: queued.analysisId, snapshotId: snapshot.snapshotId,
    document: { url: snapshot.url, title: '제목' }, htmlBytes: 100, excludedBlocks: 1,
    model: 'test-model', inputTokens: 100, outputTokens: 20,
    passages: [{ id: 'p1', selector: 'article > p', text: '발표 기회가 필요합니다.' }],
    blocks: [{ id: 'p1', kind: 'body', title: '제목', summary: '해설', checks: [{ quote: '발표 기회', status: 'opinion', reason: '이유', evidence: [] }] }],
    perspectives: [{ label: '기회 요청', entries: [{ blockId: 'p1', quote: '발표 기회', reason: '명시된 이유 없음' }] }],
  }
  const api = setup(async (_url, init) => {
    if (init.method === 'POST') {
      assert.equal(JSON.parse(await init.body.get('metadata').text()).mode, 'reader')
      return response(completed, 202)
    }
    return response(result)
  })
  assert.equal((await api.createReaderAnalyzer('https://api.example.com')(snapshot, new AbortController().signal)).kind, 'reader')
  assert.equal(api.isReaderResult({ ...result, blocks: [] }), false)
  const wrong = structuredClone(result); wrong.perspectives[0].entries[0].quote = '만든 발언'
  assert.equal(api.isReaderResult(wrong), false)
})

test('reader accepts separate comments and images but rejects invented material quotes', async()=>{
 const data={schemaVersion:'2.0',kind:'reader',analysisId:queued.analysisId,snapshotId:snapshot.snapshotId,document:{url:snapshot.url,title:'기사'},htmlBytes:100,excludedBlocks:0,model:'test',inputTokens:1,outputTokens:1,
 passages:[{id:'p1',selector:'p',text:'기사 원문'}],comments:[{id:'comment-1',selector:'.comment-body',text:'실제 댓글'}],commentAreaDetected:true,
 images:[{id:'image-1',selector:'img',url:'https://example.org/image.png',caption:'그림 설명',included:true}],
 blocks:[{id:'p1',kind:'body',title:'기사',summary:'해설',checks:[]},{id:'comment-1',kind:'opinion',title:'댓글',summary:'의견 해설',checks:[]},{id:'image-1',kind:'body',title:'그림',summary:'이미지 설명',checks:[]}],
 perspectives:[{label:'입장',entries:[{blockId:'comment-1',quote:'실제 댓글',reason:'명시된 이유 없음'}]}]};
 const api=setup(async(url,init)=>url.endsWith('/result')?response(data):response(completed,init.method==='POST'?202:200));
 assert.equal((await api.createReaderAnalyzer('https://api.example.com')(snapshot,new AbortController().signal)).comments.length,1);
 data.perspectives[0].entries[0].quote='없는 댓글';
 await assert.rejects(api.createReaderAnalyzer('https://api.example.com')(snapshot,new AbortController().signal),/형식/);
});

for (const stage of ['retry_wait', 'rate_wait']) test(`propagates ${stage} details and rejects impossible progress counters`,async()=>{
 const detail={stage,paragraphs:17,comments:5,commentAreaDetected:true,images:2,imagesCompleted:2,imagesFailed:0,attempt:2,maxAttempts:6,retryAt:Date.now()+2000};
 const seen=[];let count=0;
 const api=setup(async(url,init)=>url.endsWith('/result')?response(fixture):response(++count===1?{...queued,status:'running',phase:'summarizing',progress:detail}:completed,init.method==='POST'?202:200));
 await api.createApiAnalyzer('https://api.example.com')(snapshot,new AbortController().signal,p=>seen.push(p));
 assert.equal(seen.find(p=>p.detail)?.detail.attempt,2);
 const bad=setup(async()=>response({...queued,progress:{...detail,imagesCompleted:3}},202));
 await assert.rejects(bad.createApiAnalyzer('https://api.example.com')(snapshot,new AbortController().signal),/형식/);
});

const originalFixtures = ['limited-service-http-b666-2026-12-05', 'actual-article-http-b670-2026-12-05', 'image-capture-b671-2026-12-05'].map(dir => JSON.parse(readFileSync(new URL(`../../docs/research/${dir}/result.json`, import.meta.url),'utf8')))
test('original accepts saved body/comment/image results and rejects broken grounding', () => {
  const api = setup(() => { throw new Error('no network') })
  for (const data of originalFixtures) assert.equal(api.isOriginalResult(data), true, data.document.title)
  for (const name of ['scope-and-statistic','trial-not-causation']) {
    const data=JSON.parse(readFileSync(new URL(`../../docs/research/context-guard-b690-2026-12-06/${name}.json`,import.meta.url),'utf8'))
    assert.equal(api.isOriginalResult(data),true,name)
  }
  const bad = structuredClone(originalFixtures[0]); bad.readingUnits[0].paragraphs[0].sourceIds = ['unknown']
  assert.equal(api.isOriginalResult(bad),false)
  const omitted = structuredClone(originalFixtures[0]); omitted.readingUnits.pop()
  assert.equal(api.isOriginalResult(omitted),false)
  const fake = structuredClone(originalFixtures[1]); fake.perspectives = [{label:'invented',entries:[{blockId:fake.passages[0].id,quote:fake.passages[0].text,reason:'invented'}]}]
  assert.equal(api.isOriginalResult(fake),false)
})
test('original sends original mode, retains operation, and preserves narrative separately from source checks', async () => {
  const data = originalFixtures[0], progress=[]
  const snap = {...snapshot,snapshotId:data.snapshotId,url:data.document.url}
  let polls=0
  const api=setup(async (url,init)=>{
    const job={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing',progress:{stage:'requesting',operation:'reading_opinions',paragraphs:4,comments:4,commentAreaDetected:true,images:0,imagesCompleted:0,imagesFailed:0,attempt:1,maxAttempts:5,retryAt:0}}
    if(init.method==='POST') {assert.equal(JSON.parse(await init.body.get('metadata').text()).mode,'original'); return response(job,202)}
    if(url.endsWith('/result'))return response(data)
    polls++;return response({...job,status:'completed'})
  })
  const result=await api.createOriginalAnalyzer('https://api.example.test')(snap,new AbortController().signal,p=>progress.push(p))
  assert.equal(polls,1)
  assert.equal(progress.at(-1).detail.operation,'reading_opinions')
  assert.equal(result.readingUnits.length,2)
  assert.equal(api.originalReaderView(result).blocks[0].summary,result.sourceBlocks[0].summary)
})
test('structured failure supplies recovery advice without automatic new generation', async () => {
  let calls=0
  const api=setup(async()=>{calls++;return response({...queued,status:'failed',error:'provider failed',failure:{code:'provider_error',httpStatus:502,providerHttpStatus:503,action:'retry_later'}},202)})
  await assert.rejects(api.createOriginalAnalyzer('https://api.example.test')(snapshot,new AbortController().signal),/잠시 후 다시 분석/)
  assert.equal(calls,1)
})


test('transient status and result reads recover without a new POST or DELETE', async () => {
  const methods = []; let statusReads = 0, resultReads = 0
  const api = setup(async (url, init) => {
    methods.push(init.method ?? 'GET')
    if (init.method === 'POST') return response(queued, 202)
    if (url.endsWith('/result')) {
      if (++resultReads === 1) throw new TypeError('network disconnected')
      return response(fixture)
    }
    if (++statusReads < 3) return response({ detail: 'temporarily unavailable' }, 503)
    return response(completed)
  })
  assert.equal((await api.createApiAnalyzer('https://api.example.test')(snapshot, new AbortController().signal)).analysisId, fixture.analysisId)
  assert.deepEqual(methods, ['POST', 'GET', 'GET', 'GET', 'GET', 'GET'])
})

test('exhausted read recovery leaves the server job intact', async () => {
  const methods = []
  const api = setup((_url, init) => {
    methods.push(init.method ?? 'GET')
    return init.method === 'POST' ? response(queued, 202) : response({ detail: 'temporary outage' }, 503)
  })
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot, new AbortController().signal), /기존 분석 이어보기/)
  assert.deepEqual(methods, ['POST', 'GET', 'GET', 'GET'])
})

test('expired reads are not retried or deleted', async () => {
  const methods = []
  const api = setup((_url, init) => {
    methods.push(init.method ?? 'GET')
    return init.method === 'POST' ? response(queued, 202) : response({ detail: 'expired job' }, 404)
  })
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot, new AbortController().signal), /expired job/)
  assert.deepEqual(methods, ['POST', 'GET'])
})

test('cancellation during a read retry cancels only the existing job', async () => {
  const controller = new AbortController(), methods = []
  const api = setup(async (_url, init) => {
    methods.push(init.method ?? 'GET')
    if (init.method === 'POST') return response(queued, 202)
    if (init.method === 'DELETE') return new Response(null, {status: 204})
    controller.abort()
    return response({}, 503)
  })
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot, controller.signal), {name:'AbortError'})
  assert.deepEqual(methods, ['POST', 'GET', 'DELETE'])
})


test('resume reads the same job without compression, capture, or POST', async () => {
  const calls = [], progress = []
  const api = setup(async (url, init) => {
    calls.push(init.method ?? 'GET')
    return response(url.endsWith('/result') ? fixture : completed)
  })
  const analyze = vm.runInContext("createJobRunner('https://api.example.test', 'analysis', isAnalysisResponse)", api)
  const result = await analyze(snapshot, new AbortController().signal, p=>progress.push(p.phase), fixture.analysisId)
  assert.equal(result.analysisId, fixture.analysisId)
  assert.deepEqual(calls, ['GET','GET'])
  assert.deepEqual(progress, ['queued'])
})

test('a resumed request must match both job and snapshot identities', async () => {
  for (const wrong of [{...completed,analysisId:'other'}, {...completed,snapshotId:'other'}]) {
    const calls = []
    const api = setup(async (_url, init) => { calls.push(init.method ?? 'GET'); return response(wrong) })
    const analyze = vm.runInContext("createJobRunner('https://api.example.test', 'analysis', isAnalysisResponse)", api)
    await assert.rejects(analyze(snapshot, new AbortController().signal, undefined, fixture.analysisId), /다른/)
    assert.deepEqual(calls,['GET'])
  }
})

test('exhausted result reads retain the original job ID for resume', async () => {
  const api = setup(async (url, init) => url.endsWith('/result') ? response({},503) : response(completed,init.method==='POST'?202:200))
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot,new AbortController().signal), error => error.name==='AnalysisReadInterrupted' && error.analysisId===fixture.analysisId)
})

test('streams body preview before completion, preserving one generation and final validation', async () => {
  const data=originalFixtures[0], calls=[], progress=[]
  const input={...snapshot,snapshotId:data.snapshotId,url:data.document.url}
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
  const finished={...running,status:'completed'}
  const api=setup(async (url,init)=>{
    calls.push([url,init.method??'GET'])
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events')){
      const bytes=new TextEncoder().encode('event:analysis\r\ndata:'+JSON.stringify({job:running,preview:{readingUnits:data.readingUnits}})+'\r\n\r\n:heartbeat\n\nevent:analysis\ndata:'+JSON.stringify({job:finished})+'\n\n')
      return new Response(new ReadableStream({start(c){for(let i=0;i<bytes.length;i+=7)c.enqueue(bytes.slice(i,i+7));c.close()}}),{headers:{'Content-Type':'text/event-stream'}})
    }
    if(url.endsWith('/result'))return response(data)
    throw new Error('unexpected poll')
  })
  const result=await api.createOriginalAnalyzer('https://api.example.test')(input,new AbortController().signal,p=>progress.push(p))
  assert.equal(result.analysisId,data.analysisId)
  assert.ok(progress.some(p=>p.preview?.readingUnits[0].title===data.readingUnits[0].title))
  assert.deepEqual(calls.map(c=>c[1]),['POST','GET','GET'])
})

test('a broken stream resumes polling without a second POST or DELETE',async()=>{
  const data=originalFixtures[0],calls=[]
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
  const api=setup(async(url,init)=>{
    calls.push(init.method??'GET')
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events'))return new Response('event:analysis\ndata:{broken}\n\n',{headers:{'Content-Type':'text/event-stream'}})
    return response(url.endsWith('/result')?data:{...running,status:'completed'})
  })
  await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal)
  assert.deepEqual(calls,['POST','GET','GET','GET'])
})

test('generated text grows before final JSON, resets on retry, then switches to verified preview', async () => {
  const data=originalFixtures[0], progress=[]
  const input={...snapshot,snapshotId:data.snapshotId,url:data.document.url}
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
  const frames=[
    {job:running,preview:null,draft:{revision:1,text:'첫 문'}},
    {job:running,preview:null,draft:{revision:1,text:'첫 문장을 쓰고 있어요.'}},
    {job:running,preview:null,draft:{revision:2,text:''}},
    {job:running,preview:null,draft:{revision:2,text:'다시 작성한 문장'}},
    {job:running,preview:{readingUnits:data.readingUnits},draft:null},
    {job:{...running,status:'completed'},preview:null,draft:null},
  ]
  const api=setup(async(url,init)=>{
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
    if(url.endsWith('/result'))return response(data)
    throw new Error('unexpected request')
  })
  await api.createOriginalAnalyzer('https://api.example.test')(input,new AbortController().signal,p=>progress.push(p))
  assert.deepEqual(progress.filter(p=>p.draft).map(p=>p.draft.text),['첫 문','첫 문장을 쓰고 있어요.','','다시 작성한 문장'])
  assert.equal(progress.at(-1).draft,null)
  assert.ok(progress.at(-1).preview)
})

test('context guidance distinguishes unanalysed from empty and rejects invented source quotes',()=>{
 const api=setup(()=>{throw new Error('no request expected')})
 const passages=[{id:'p1',text:'수업 시간만 제한합니다.'}]
 const card={id:'g1',kind:'scope',heading:'수업 중 제한',anchor:{sourceId:'$title',quote:'전면 금지'},related:[{sourceId:'p1',quote:'수업 시간만 제한합니다.'}],explanation:'적용 시간을 구분해요.',boundary:'쉬는 시간까지 금지한다는 뜻은 아니에요.'}
 assert.equal(api.validContextGuard({status:'completed',cards:[card],rejected:0},passages,'전면 금지'),true)
 assert.equal(api.validContextGuard({status:'completed',cards:[],rejected:0},passages,''),true)
 assert.equal(api.validContextGuard({status:'not_analyzed',cards:[card],rejected:0},passages,'전면 금지'),false)
 assert.equal(api.validContextGuard({status:'completed',cards:[{...card,related:[{sourceId:'p1',quote:'쉬는 시간도 금지'}]}],rejected:0},passages,'전면 금지'),false)
})
