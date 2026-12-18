import test from 'node:test';import assert from 'node:assert/strict';
import {pageText} from '../src/web-tools.mjs';import {compactWebOutput} from '../src/web-output.mjs';
test('late source facts remain reachable through bounded exact excerpts',()=>{
 const page=pageText('<main>'+('<p>앞부분 내용 abcdefghijklmnopqrstuvwxyz</p>'.repeat(1600))+'<h2 id="late-fact">Target symbol</h2><p>EXACT_LATE_FACT</p></main>','https://example.org/docs');
 assert.ok(page.text.indexOf('EXACT_LATE_FACT')>24000);
 let offset=0,rebuilt='',rounds=0;
 while(offset<page.text.length){const out=compactWebOutput({...page,text:page.text.slice(offset,offset+24000),text_offset:offset,text_total_chars:page.text.length});assert.ok(Buffer.byteLength(JSON.stringify(out))<=8000);assert.equal(out.text,page.text.slice(offset,offset+out.text.length));rebuilt+=out.text;offset+=out.text.length;assert.ok(++rounds<100);}
 assert.equal(rebuilt,page.text);assert.match(rebuilt,/EXACT_LATE_FACT/);
});
test('find targets a late section without sending preceding navigation',()=>{
 const page=pageText('<main>'+('prefix '.repeat(6000))+'<h2 id="Path.read_text">read_text</h2><p>EXACT_SECTION_FACT</p></main>','https://example.org/docs',{find:'read_text'});
 assert.equal(page.find_matched,true);assert.match(page.text,/EXACT_SECTION_FACT/);assert.doesNotMatch(page.text,/prefix/);
});
test('excerpt guidance prioritizes finding missing symbols and keeps section scope',()=>{
 const out=compactWebOutput({url:'https://example.org/docs',find:'read_text',text:'x'.repeat(30000)});assert.match(out.excerpt_note,/before paging/);assert.match(out.excerpt_note,/preserve the same find/);assert.equal(out.find,'read_text');
});
