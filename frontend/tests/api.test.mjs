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
test('parent comment references survive reader conversion and reject missing or cyclic parents',()=>{
 const api=setup(()=>{throw new Error('no network')})
 const data=structuredClone(originalFixtures.find(data=>data.comments.length>=2))
 const [parent,child]=data.comments
 data.context={commentParents:{[child.id]:parent.id}}
 assert.equal(api.isOriginalResult(data),true)
 assert.equal(api.originalReaderView(data).context.commentParents[child.id],parent.id)
 for(const parents of [{[child.id]:'missing'},{[child.id]:child.id},{[child.id]:parent.id,[parent.id]:child.id},{[child.id]:42}]){
  assert.equal(api.isOriginalResult({...data,context:{commentParents:parents}}),false)
 }
})
test('original accepts saved body/comment/image results and rejects broken grounding', () => {
  const api = setup(() => { throw new Error('no network') })
  for (const data of originalFixtures) assert.equal(api.isOriginalResult(data), true, data.document.title)
  for (const name of ['scope-and-statistic','trial-not-causation']) {
    const data=JSON.parse(readFileSync(new URL(`../../docs/research/context-guard-b690-2026-12-06/${name}.json`,import.meta.url),'utf8'))
    assert.equal(api.isOriginalResult(data),true,name)
  }
  for (const name of ['govuk','microsoft']) {
    const data=JSON.parse(readFileSync(new URL(`../../docs/research/context-guard-b691-2026-12-06/${name}.json`,import.meta.url),'utf8'))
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

function checkedPreviewFixture(data, revision, withCard = false) {
  const preview = { revision, document: structuredClone(data.document), passages: structuredClone(data.passages),
    readingUnits: structuredClone(data.readingUnits), contextGuard: null }
  if (withCard) preview.contextGuard = { status: 'partial', rejected: 0,
    coverage: { method: 'model_review', reviewedSourceIds: [], unreviewedSourceIds: ['$title', ...data.passages.map(p=>p.id)] },
    cards: [{ id: 'early-card', kind: 'condition', heading: '연결된 조건',
      anchor: {sourceId:data.passages[0].id,quote:data.passages[0].text},
      related: [{sourceId:data.passages[1].id,quote:data.passages[1].text}],
      explanation: '두 원문을 함께 읽는 안내입니다.', boundary: '외부 사실 확인은 하지 않았어요.' }] }
  return preview
}

test('context text streams beside checked body, replaces retries, and rejects stale draft replay', async () => {
  const data=originalFixtures[0], progress=[], calls=[]
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
  const draft=(revision,text,stage='context-review')=>({revision,text,stage})
  const frames=[
    {job:running,preview:checkedPreviewFixture(data,1),contextDraft:draft(1,'함께')},
    {job:running,contextDraft:draft(1,'함께 읽을 조건이에요.')},
    {job:running,contextDraft:draft(2,'')},
    {job:running,contextDraft:draft(2,'수정된 안내예요.')},
    {job:running,contextDraft:draft(1,'오래된 안내')},
    {job:running,contextDraft:null},
    {job:running,contextDraft:draft(2,'닫힌 안내')},
    {job:running,contextDraft:draft(3,'새로운 연결을 확인해요.','context-anchor')},
    {job:{...running,status:'completed'},contextDraft:null},
  ]
  const api=setup(async(url,init)=>{
    calls.push(init.method??'GET')
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
    assert.ok(url.endsWith('/result'))
    assert.equal(progress.at(-1).contextDraft,null,'clear before waiting for the final result request')
    return response(data)
  })
  await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
  const streamed=progress.filter(p=>p.preview)
  assert.deepEqual(streamed.map(p=>p.contextDraft?.text??null),['함께','함께 읽을 조건이에요.','','수정된 안내예요.','수정된 안내예요.',null,null,'새로운 연결을 확인해요.',null])
  assert.ok(streamed.every(p=>p.preview.revision===1 && !p.draft))
  assert.deepEqual(calls,['POST','GET','GET'])
})

test('invalid context drafts clear provisional text and recover only the same job', async () => {
  const data=originalFixtures[0]
  const invalid=[
    {revision:0,stage:'context-review',text:'invalid'},
    {revision:1.5,stage:'context-review',text:'invalid'},
    {revision:2,stage:'internal-reasoning',text:'private'},
    {revision:2,stage:'context-review',text:{reason:'private'}},
    {revision:2,stage:'context-review',reason:'private'},
    {revision:1,stage:'context-graph',text:'stage changed without a new revision'},
  ]
  for (const contextDraft of invalid) {
    const progress=[],calls=[]
    const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
    const frames=[{job:running,contextDraft:{revision:1,stage:'context-review',text:'검토 전 안내'}},{job:running,contextDraft}]
    const api=setup(async(url,init)=>{
      calls.push(init.method??'GET')
      if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
      if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
      assert.equal(progress.at(-1).contextDraft,null)
      return response(url.endsWith('/result')?data:{...running,status:'completed'})
    })
    await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
    assert.ok(progress.some(p=>p.contextDraft?.text==='검토 전 안내'))
    assert.ok(progress.every(p=>!p.contextDraft||p.contextDraft.text==='검토 전 안내'))
    assert.deepEqual(calls,['POST','GET','GET','GET'])
  }
})

test('EOF, broken stream, and other snapshot clear context drafts before read-only recovery', async () => {
  const data=originalFixtures[0]
  for(const ending of ['eof','broken','snapshot']) {
    const progress=[],calls=[]
    const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
    const good={job:running,contextDraft:{revision:1,stage:'context-review',text:'임시 안내'}}
    const tail=ending==='broken'?'event:analysis\ndata:{broken}\n\n':ending==='snapshot'?'event:analysis\ndata:'+JSON.stringify({job:{...running,snapshotId:'other-snapshot'},contextDraft:{revision:2,stage:'context-review',text:'다른 글'}})+'\n\n':''
    const api=setup(async(url,init)=>{
      calls.push(init.method??'GET')
      if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
      if(url.endsWith('/events'))return new Response('event:analysis\ndata:'+JSON.stringify(good)+'\n\n'+tail,{headers:{'Content-Type':'text/event-stream'}})
      assert.equal(progress.at(-1).contextDraft,null,'disconnect clears before polling')
      return response(url.endsWith('/result')?data:{...running,status:'completed'})
    })
    await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
    assert.ok(progress.some(p=>p.contextDraft?.text==='임시 안내'))
    assert.ok(progress.every(p=>p.contextDraft?.text!=='다른 글'))
    assert.deepEqual(calls,['POST','GET','GET','GET'])
  }
})

test('failure and explicit cancellation never retain a context draft as a result', async () => {
  const data=originalFixtures[0]
  for(const ending of ['failed','abort']) {
    const progress=[],calls=[],controller=new AbortController()
    const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
    const frames=[{job:running,contextDraft:{revision:1,stage:'context-repair',text:'검토 중 안내'}},
      {job:{...running,status:'failed',error:'검증 실패'},contextDraft:null}]
    const api=setup(async(url,init)=>{
      calls.push(init.method??'GET')
      if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
      if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
      if(init.method==='DELETE')return new Response(null,{status:204})
      throw new Error('no result or polling after terminal failure')
    })
    await assert.rejects(api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},controller.signal,p=>{
      progress.push(p)
      if(ending==='abort'&&p.contextDraft)controller.abort()
    }),ending==='failed'?/검증 실패/:/abort/i)
    assert.equal(progress.at(-1).contextDraft,null)
    assert.equal(calls.filter(c=>c==='POST').length,1)
    assert.equal(calls.includes('DELETE'),ending==='abort')
  }
})

test('checked previews preserve original-mode source coverage beyond the old 200-unit cap', () => {
  const api=setup(()=>{throw new Error('no provider request')})
  for(const count of [201,1000]) {
    const passages=Array.from({length:count},(_,i)=>({id:`p${i}`,selector:`#p${i}`,text:`원문 목록 항목 ${i}`}))
    const units=passages.map(p=>({id:`u-${p.id}`,title:'항목 안내',sourceIds:[p.id],paragraphs:[{sourceIds:[p.id],text:p.text}]}))
    const preview={revision:1,document:{url:snapshot.url,title:'긴 원문'},passages,readingUnits:units,contextGuard:null}
    assert.equal(api.isReadingPreview(preview,snapshot.url),true)
    const grouped={...preview,readingUnits:[{id:'group',title:'목록 안내',sourceIds:passages.map(p=>p.id),paragraphs:units.flatMap(u=>u.paragraphs)}]}
    assert.equal(api.isReadingPreview(grouped,snapshot.url),true)
    const missing=structuredClone(grouped);missing.readingUnits[0].paragraphs.pop()
    assert.equal(api.isReadingPreview(missing,snapshot.url),false,'long previews still require complete source coverage')
  }
})

test('checked body and context snapshots arrive before completion without stale or legacy rollback', async () => {
  const data=originalFixtures[0], progress=[], calls=[]
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing',progress:{operation:'reading_context',stage:'requesting',paragraphs:data.passages.length,comments:0,commentAreaDetected:false,images:0,imagesCompleted:0,imagesFailed:0,attempt:1,maxAttempts:2,retryAt:0}}
  const first=checkedPreviewFixture(data,1), second=checkedPreviewFixture(data,2,true)
  const stale=checkedPreviewFixture(data,1);stale.readingUnits[0].title='오래된 본문'
  const frames=[first,second,stale,{readingUnits:stale.readingUnits}].map(preview=>({job:running,preview}))
  frames.push({job:running,preview:null,draft:{revision:99,text:'늦은 작성 중 문구'}})
  frames.push({job:{...running,status:'completed'}})
  const api=setup(async(url,init)=>{
    calls.push(init.method??'GET')
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
    if(url.endsWith('/result'))return response(data)
    throw new Error('unexpected poll')
  })
  await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
  const early=progress.filter(p=>p.preview)
  assert.deepEqual(early.map(p=>p.preview.revision),[1,2,2,2,2])
  assert.equal(early[0].preview.contextGuard,null)
  assert.equal(early[1].preview.contextGuard.cards[0].id,'early-card')
  assert.equal(early[1].detail.operation,'reading_context')
  assert.ok(early.every(p=>p.preview.readingUnits[0].title!=='오래된 본문'))
  assert.equal(early.at(-1).draft,null)
  assert.deepEqual(calls,['POST','GET','GET'])
})

test('invalid early grounding or source identity falls back to reading the same job', async () => {
  const data=originalFixtures[0]
  const mutations=[
    p=>{p.document.url='https://different.example/article'},
    p=>{p.revision=0},
    p=>{delete p.passages},
    p=>{p.passages[1].id=p.passages[0].id},
    p=>{p.readingUnits[0].sourceIds=['invented']},
    p=>{p.contextGuard.cards[0].related[0].quote='원문에 없는 새 인용문'},
    p=>{p.contextGuard.coverage.unreviewedSourceIds.pop()},
  ]
  for(const mutate of mutations) {
    const progress=[],calls=[],bad=checkedPreviewFixture(data,2,true);mutate(bad)
    const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
    const frames=[{job:running,preview:checkedPreviewFixture(data,1)},{job:running,preview:bad}]
    const api=setup(async(url,init)=>{
      calls.push(init.method??'GET')
      if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
      if(url.endsWith('/events'))return new Response(frames.map(frame=>'event:analysis\ndata:'+JSON.stringify(frame)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
      return response(url.endsWith('/result')?data:{...running,status:'completed'})
    })
    await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
    assert.ok(progress.some(p=>p.preview?.revision===1))
    assert.ok(progress.every(p=>!p.preview||p.preview.revision===1))
    assert.deepEqual(calls,['POST','GET','GET','GET'])
  }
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

test('context review coverage must partition the original sources and cannot claim completion with gaps',()=>{
 const api=setup(()=>{throw new Error('no network')})
 const passages=[{id:'p1',text:'첫 문단'},{id:'p2',text:'다음 문단'}]
 const report={status:'partial',cards:[],rejected:0,coverage:{method:'model_review',reviewedSourceIds:['$title','p1'],unreviewedSourceIds:['p2']}}
 assert.equal(api.validContextGuard(report,passages,'제목'),true)
 assert.equal(api.validContextGuard({...report,status:'completed'},passages,'제목'),false)
 const duplicate=structuredClone(report);duplicate.coverage.reviewedSourceIds.push('p2')
 assert.equal(api.validContextGuard(duplicate,passages,'제목'),false)
 const omitted=structuredClone(report);omitted.coverage.unreviewedSourceIds=[]
 assert.equal(api.validContextGuard(omitted,passages,'제목'),false)
})

test('table citations preserve the final exception beyond six cells and enforce content budget',()=>{
 const api=setup(()=>{throw new Error('no network')})
 const passages=Array.from({length:8},(_,i)=>({id:`cell-${i}`,text:i===7?'그 밖의 항목은 제외됩니다.':`표의 값 ${i}`}))
 const card={id:'g1',kind:'scope',heading:'표의 적용 범위',anchor:{sourceId:'$title',quote:'기본 규칙'},related:passages.map(p=>({sourceId:p.id,quote:p.text})),explanation:'표의 값과 예외를 함께 확인해요.',boundary:'이 표에 명시된 항목에 대한 설명이에요.'}
 assert.equal(api.validContextGuard({status:'completed',cards:[card],rejected:0},passages,'기본 규칙'),true)
 const large=Array.from({length:11},(_,i)=>({id:`cell-${i}`,text:'x'.repeat(1200)}))
 assert.equal(api.validContextGuard({status:'completed',cards:[{...card,related:large.map(p=>({sourceId:p.id,quote:p.text}))}],rejected:0},large,'기본 규칙'),false)
})


test('accumulated context batches retain more than 24 checked cards without allowing invalid quotes',()=>{
 const api=setup(()=>{throw new Error('no network')})
 const passages=Array.from({length:50},(_,i)=>({id:`p${i}`,text:`원문 ${i}의 조건`}))
 const cards=Array.from({length:25},(_,i)=>({id:`g${i}`,kind:'condition',heading:`조건 ${i}`,anchor:{sourceId:`p${i*2}`,quote:passages[i*2].text},related:[{sourceId:`p${i*2+1}`,quote:passages[i*2+1].text}],explanation:'원문의 적용 조건을 함께 확인합니다.',boundary:'명시된 범위의 안내입니다.'}))
 const report={status:'completed',cards,rejected:0,coverage:{method:'model_review',reviewedSourceIds:passages.map(p=>p.id),unreviewedSourceIds:[]}}
 assert.equal(api.validContextGuard(report,passages,''),true)
 const invalid=structuredClone(report);invalid.cards[24].related[0].quote='존재하지 않는 인용'
 assert.equal(api.validContextGuard(invalid,passages,''),false)
 assert.equal(api.validContextGuard({...report,cards:Array.from({length:2401},(_,i)=>({...cards[0],id:`overflow-${i}`}))},passages,''),false)
})


test('context previews accept an empty supplementary note without relaxing original quote checks', async () => {
  const data=originalFixtures[0],progress=[]
  const validation=setup(()=>{throw new Error('no network')})
  const checkedFixture=checkedPreviewFixture(data,1,true)
  for(const boundary of ['',undefined,null,1,' ','x'.repeat(351)]) {
    const report=structuredClone(checkedFixture.contextGuard);report.cards[0].boundary=boundary
    assert.equal(validation.validContextGuard(report,data.passages,data.document.title),boundary==='')
  }
  const running={analysisId:data.analysisId,snapshotId:data.snapshotId,status:'running',phase:'summarizing'}
  const preview=checkedPreviewFixture(data,1,true);preview.contextGuard.cards[0].boundary=''
  const badQuote=structuredClone(preview);badQuote.revision=2;badQuote.contextGuard.cards[0].related[0].quote='없는 원문'
  const missingNote=structuredClone(preview);missingNote.revision=3;delete missingNote.contextGuard.cards[0].boundary
  const wrongNote=structuredClone(preview);wrongNote.revision=4;wrongNote.contextGuard.cards[0].boundary=null
  const frames=[{job:running,preview},{job:running,preview:badQuote},{job:running,preview:missingNote},{job:running,preview:wrongNote},{job:{...running,status:'completed'}}]
  const api=setup(async(url,init)=>{
    if(init.method==='POST')return new Response(JSON.stringify(running),{status:202,headers:{'X-ScrollFact-Events':'1'}})
    if(url.endsWith('/events'))return new Response(frames.map(f=>'event:analysis\ndata:'+JSON.stringify(f)+'\n\n').join(''),{headers:{'Content-Type':'text/event-stream'}})
    if(url.endsWith('/result'))return response(data)
    return response({...running,status:'completed'})
  })
  await api.createOriginalAnalyzer('https://api.example.test')({...snapshot,snapshotId:data.snapshotId,url:data.document.url},new AbortController().signal,p=>progress.push(p))
  const checked=progress.filter(p=>p.preview?.contextGuard?.cards?.length)
  assert.ok(checked.length>0)
  assert.ok(checked.every(p=>p.preview.revision===1&&p.preview.contextGuard.cards[0].boundary===''))
})


test('short overview preview is independent of body coverage, and final overview stage is accepted',()=>{
 const api=setup(()=>{throw new Error('no provider request')})
 const data=structuredClone(originalFixtures[0]);data.overview='글의 쟁점과 주요 조건을 정리한 짧은 요약이에요.'
 data.stages.push({stage:'overview',model:'openai/gpt-oss-120b',inputTokens:100,outputTokens:30})
 assert.equal(api.isOriginalResult(data),true)
 const preview={revision:1,document:{...data.document,url:snapshot.url},passages:data.passages,readingUnits:[],contextGuard:null,overview:data.overview}
 assert.equal(api.isReadingPreview(preview,snapshot.url),true)
 // A pending source snapshot carries context prose before overview completes.
 assert.equal(api.isReadingPreview({...preview,overview:''},snapshot.url),true)
 assert.equal(api.isReadingPreview({...preview,overview:'가'.repeat(351)},snapshot.url),false)
 assert.equal(api.isOriginalResult({...data,overview:{text:'invalid'}}),false)
})

test('partial original results accept omitted nullable HTTP status, keeping validated content',()=>{
 const api=setup(()=>{}),data=structuredClone(originalFixtures[0])
 data.issues=[{stage:'context',code:'context_review_incomplete',message:'일부 원문 검토가 남았어요.'}]
 assert.equal(api.isOriginalResult(data),true)
 data.issues[0].providerHttpStatus='503'
 assert.equal(api.isOriginalResult(data),false)
})

test('selective partial opinion results preserve grounded assignments but cannot claim full coverage',()=>{
 const api=setup(()=>{throw Error('no network')});const data=structuredClone(originalFixtures[0]);
 data.readingMode='selective';data.opinionStatus='partial';const first=data.perspectives[0].entries[0];
 data.perspectives=[{label:'완료한 분류',entries:[first]}];data.commentInterpretations=data.commentInterpretations.filter(c=>c.blockId===first.blockId);
 assert.equal(api.isOriginalResult(data),true);
 data.opinionStatus='analyzed';assert.equal(api.isOriginalResult(data),false);
 data.opinionStatus='partial';data.commentInterpretations[0].blockId='unknown';assert.equal(api.isOriginalResult(data),false);
});

test('opinion overview accepts explicit common-target stances, rejects malformed metadata',()=>{
 const api=setup(()=>{}),base=structuredClone(originalFixtures[0]);
 assert.equal(api.isOriginalResult(base),true);
 for(const stance of ['support','oppose','skeptical','other','off_topic']){
  const data=structuredClone(base);data.perspectives[0].stance=stance;data.perspectives[0].target='방과 후 학습실 확대';
  assert.equal(api.isOriginalResult(data),true,stance);
 }
 for(const metadata of [{stance:'agree',target:'확대'},{stance:'support'},{target:'확대'},{stance:'support',target:''}]){
  const data=structuredClone(base);Object.assign(data.perspectives[0],metadata);assert.equal(api.isOriginalResult(data),false);
 }
});


test('AI reading layout preserves source-linked comparison and conditions',()=>{
 const data=originalFixtures[0],api=setup(()=>{}),report=checkedPreviewFixture(data,1,true).contextGuard;
 const c=report.cards[0];c.layout={comparison:[{label:'원문',text:'첫 설명',sourceId:c.anchor.sourceId},{label:'조건',text:'추가 조건',sourceId:c.related[0].sourceId}],conditions:[]};
 assert.equal(api.validContextGuard(report,data.passages,data.document.title),true);
 c.layout.comparison[1].sourceId='invented';assert.equal(api.validContextGuard(report,data.passages,data.document.title),false);
 c.layout.comparison[1].sourceId=c.related[0].sourceId;c.layout.comparison.pop();assert.equal(api.validContextGuard(report,data.passages,data.document.title),false);
});

test('partial external verification requires evidence and preserves the unverified contract',()=>{
 const api=setup(()=>{}),data=structuredClone(originalFixtures[0]);
 const block=data.sourceBlocks.find(b=>data.passages.some(p=>p.id===b.id));
 block.checks=[{quote:data.passages.find(p=>p.id===block.id).text,status:'supported',reason:'공식 자료의 해당 구절과 일치',evidence:[{url:'https://example.org/record',quote:'공식 근거',sourceType:'primary_record'}]}];
 assert.equal(api.isOriginalResult(data),false);
 data.verificationStatus='partial';assert.equal(api.isOriginalResult(data),true);
 const valid=structuredClone(data);
 block.checks[0].evidence=[];assert.equal(api.isOriginalResult(data),false);
 for(const url of ['http://example.org/record','https://user:secret@example.org/record']){
  const x=structuredClone(valid);x.sourceBlocks.find(b=>b.id===block.id).checks[0].evidence[0].url=url;assert.equal(api.isOriginalResult(x),false);
 }
 const x=structuredClone(valid);x.sourceBlocks.find(b=>b.id===block.id).checks[0].evidence[0].quote='';assert.equal(api.isOriginalResult(x),false);
});

test('lost upload acceptance retries identical payload/key and completes the same job', async () => {
  const posts=[],progress=[]
  const api=setup(async(url,init)=>{
    if(init.method==='POST'){
      posts.push(init)
      if(posts.length===1)throw new TypeError('Failed to fetch')
      return response(completed,202)
    }
    assert.ok(url.endsWith('/result'))
    return response(fixture)
  })
  const result=await api.createApiAnalyzer('https://api.example.test')(snapshot,new AbortController().signal,p=>progress.push(p))
  assert.equal(result.analysisId,fixture.analysisId)
  assert.equal(posts.length,2)
  assert.equal(posts[0].body,posts[1].body)
  assert.equal(posts[0].headers['Idempotency-Key'],posts[1].headers['Idempotency-Key'])
  assert.ok(progress.some(p=>p.connection==='recovering'))
})

test('temporary gateway failure during upload recovers automatically', async()=>{
  let posts=0
  const api=setup(async(_url,init)=>init.method==='POST'
    ? ++posts<3?response({detail:'gateway unavailable'},503):response(completed,202)
    :response(fixture))
  assert.equal((await api.createApiAnalyzer('https://api.example.test')(snapshot,new AbortController().signal)).analysisId,fixture.analysisId)
  assert.equal(posts,3)
})

test('permanent network outage is bounded and never leaks raw fetch errors',async()=>{
  let posts=0
  const api=setup(async()=>{posts++;throw new TypeError('Failed to fetch')})
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot,new AbortController().signal),error=>{
    assert.match(error.message,/분석 서버와 연결되지/)
    assert.doesNotMatch(error.message,/Failed to fetch/)
    return true
  })
  assert.equal(posts,3)
})

test('cancelling upload recovery prevents another upload',async()=>{
  let posts=0
  const controller=new AbortController()
  const api=setup(async()=>{posts++;throw new TypeError('Failed to fetch')})
  await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot,controller.signal,p=>{
    if(p.connection==='recovering')controller.abort()
  }),{name:'AbortError'})
  assert.equal(posts,1)
})

test('invalid upload input and unconfigured providers are not retried',async()=>{
  for(const status of [400,401,403,409,413,503]){
    let posts=0
    const api=setup(async()=>{posts++;return response({code:'reader_unconfigured',detail:'설정 확인 필요'},status)})
    await assert.rejects(api.createApiAnalyzer('https://api.example.test')(snapshot,new AbortController().signal),/설정 확인 필요/)
    assert.equal(posts,1)
  }
})
