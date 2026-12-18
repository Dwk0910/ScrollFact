import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
import {stripTypeScriptTypes} from 'node:module'
const {readReplyStream}=await import('data:text/javascript,'+encodeURIComponent(stripTypeScriptTypes(readFileSync(new URL('../src/replyGuard/stream.ts',import.meta.url),'utf8'))))
test('real chunks render Korean drafts before a checked final result',async()=>{
 const encoder=new TextEncoder(),events=[];let push
 const stream=new ReadableStream({start(c){push=c}})
 const result=readReplyStream(new Response(stream),new AbortController().signal,e=>events.push(e))
 for(const b of encoder.encode('event: draft\r\ndata: {"text":"원문을"}\r\n\r\n'))push.enqueue(Uint8Array.of(b))
 await new Promise(r=>setTimeout(r,5));assert.equal(events[0].data.text,'원문을')
 push.enqueue(encoder.encode('event: result\ndata: {"status":"no_issue"}\n\n'));push.close()
 assert.equal((await result).status,'no_issue')
})
test('truncated or failed streams never count as a completed review',async()=>{
 await assert.rejects(()=>readReplyStream(new Response('event: draft\ndata: {"text":"일부"}\n\n'),new AbortController().signal,()=>{}),/중간에/)
 await assert.rejects(()=>readReplyStream(new Response('event: failure\ndata: {"detail":"연결 중단"}\n\n'),new AbortController().signal,()=>{}),/연결 중단/)
})
