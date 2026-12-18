import test from 'node:test';import assert from 'node:assert/strict';import {webPayload} from '../src/web-payload.mjs';import {prepareWebEvidence} from '../src/web-progress.mjs';import {addReadPageSources} from '../src/web-sources.mjs';
const source={sources:[{url:'https://example.com/page'}]};
const wrappers=x=>[JSON.stringify(x),'Wall time: 0.1234 seconds\nOutput:\n'+JSON.stringify(x),JSON.stringify([{type:'input_text',text:'Wall time: 0.1234 seconds\nOutput:'},{type:'input_text',text:JSON.stringify(x)}]),JSON.stringify({content:[{type:'text',text:JSON.stringify(x)}]})];
test('native Codex timing headers and content arrays preserve evidence',()=>{for(const value of wrappers(source))assert.deepEqual(webPayload(value),source);});
test('native wrapped output triggers source read then adds source link',()=>{
 for(const wrap of wrappers(source)){
  const b={messages:[{role:'user',content:'Question'},{role:'assistant',tool_calls:[{id:'a',function:{name:'mcp__gemini_web__web_search'}}]},{role:'tool',tool_call_id:'a',content:wrap}],tools:[{type:'function',function:{name:'mcp__gemini_web__read_page',parameters:{type:'object',properties:{url:{type:'string'}}}}}]};
  assert.ok(prepareWebEvidence(b,{choices:[{message:{content:'Answer'}}]}));
  b.messages.push({role:'assistant',tool_calls:[{id:'b',function:{name:'mcp__gemini_web__read_page'}}]},{role:'tool',tool_call_id:'b',content:wrappers({url:'https://example.com/page',title:'Source',text:'Evidence'})[1]});
  assert.match(addReadPageSources(b,{choices:[{message:{content:'Answer'}}]}).choices[0].message.content,/https:\/\/example.com\/page/);
 }
});
