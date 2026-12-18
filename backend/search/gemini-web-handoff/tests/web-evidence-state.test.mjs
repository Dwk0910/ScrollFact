import test from 'node:test';import assert from 'node:assert/strict';
import {webEvidenceState} from '../src/web-evidence-state.mjs';import {prepareWebProgress,prepareWebEvidence} from '../src/web-progress.mjs';
const tools=[{type:'function',function:{name:'web_search'}},{type:'function',function:{name:'read_page',parameters:{type:'object',properties:{url:{type:'string'}}}}}];
const base=()=>({messages:[{role:'user',content:'latest version?'}],tools});
function event(b,name,args,data){const id=String(b.messages.length);b.messages.push({role:'assistant',tool_calls:[{id,function:{name,arguments:JSON.stringify(args)}}]},{role:'tool',tool_call_id:id,content:JSON.stringify(data)});}
const answer=t=>({choices:[{message:{content:t}}]});
test('redirect and fragment aliases are read evidence but arbitrary outbound links are not',()=>{
 const b=base();event(b,'read_page',{url:'https://example.org/start'},{url:'https://example.org/release',text:'Version 1.2.3',links:[{url:'https://example.org/unread'}]});
 assert.equal(prepareWebEvidence(b,answer('1.2.3 [release](https://example.org/start#release)')),null);
 assert.ok(prepareWebEvidence(b,answer('1.2.3 [other](https://example.org/unread)')));
 assert.equal(webEvidenceState(b).pages.has('https://example.org/unread'),false);
});
test('later search does not invalidate an already read supporting source',()=>{
 const b=base();event(b,'read_page',{url:'https://example.org/release'},{url:'https://example.org/release',text:'Version 1.2.3'});event(b,'web_search',{query:'more context'},{sources:[{url:'https://other.org/context'}]});
 assert.equal(prepareWebEvidence(b,answer('1.2.3 [release](https://example.org/release)')),null);
 assert.ok(prepareWebEvidence(b,answer('2.3.4 [other](https://other.org/context)')));
});
test('changed queries with unchanged primary evidence stop until a genuinely new page arrives',()=>{
 const b=base(),page={url:'https://example.org/releases',text:'1.2.3 Latest Release'};
 for(let n=0;n<2;n++)event(b,'web_search',{query:'query '+n,preferred_domains:['example.org']},{sources:[{url:'https://other.org/'+n}],pages:[page]});
 assert.equal(prepareWebProgress(b).reason,'web_search_no_progress');
 event(b,'read_page',{url:page.url},page);assert.ok(prepareWebProgress(b));
 event(b,'read_page',{url:'https://example.org/1.2.3'},{url:'https://example.org/1.2.3',text:'Actual release date'});assert.equal(prepareWebProgress(b),null);
});
test('one new read failure permits a new search, repeating that failure cannot reset a loop',()=>{
 const b=base();event(b,'web_search',{query:'x'},{sources:[]});event(b,'web_search',{query:'x'},{sources:[]});
 event(b,'read_page',{url:'https://example.org/a'},{error:'timeout'});assert.equal(prepareWebProgress(b),null);
 event(b,'web_search',{query:'x'},{sources:[]});event(b,'web_search',{query:'x'},{sources:[]});event(b,'read_page',{url:'https://example.org/a'},{error:'timeout'});assert.ok(prepareWebProgress(b));
});
test('native truncation of the same source is not evidence progress or a reason to discard the full source',()=>{
 const b=base(),url='https://example.org/releases';
 event(b,'web_search',{query:'latest version',preferred_domains:['example.org']},{pages:[{url,text:'Version 1.2.3 Latest Release. Original historical table.'}],sources:[{url}]});
 event(b,'web_search',{query:'current version date',preferred_domains:['example.org']},{pages:[{url,text:'Version 1.2.3 Latest Release. …7 tokens truncated… table.'}],sources:[{url}]});
 assert.ok(prepareWebProgress(b));assert.match(webEvidenceState(b).pages.get(url).text,/Original historical table/);
});
