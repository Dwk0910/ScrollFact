import test from 'node:test';import assert from 'node:assert/strict';import {pageText} from '../src/web-tools.mjs';
test('exact requested document fragment exposes relevant evidence beyond initial page limit',()=>{
 const html='<title>API</title><main><a href="#read_text">Contents</a><p>'+('unrelated '.repeat(4000))+'</p><dt id="read_text">read_text(encoding=None)</dt><dd>Returns a string. Use encoding UTF-8.</dd></main>';
 const plain=pageText(html,'https://example.org/api');assert.ok(!plain.text.slice(0,24000).includes('Returns a string'));assert.ok(plain.text.includes('Returns a string'));
 const anchored=pageText(html,'https://example.org/api#read_text');assert.ok(anchored.text.startsWith('read_text'));assert.ok(anchored.text.includes('Returns a string'));assert.equal(anchored.excerpt_scope,'requested_fragment');assert.equal(anchored.anchor,'read_text');
});
test('fragment matches actual exact id rather than link or commented fake target',()=>{
 const html='<!-- <p id="target">fake</p> --><main><a href="#target">nav</a><p id="target-other">wrong</p><p id="target">right</p></main>';
 assert.equal(pageText(html,'https://example.org/#target').text,'right');assert.equal(pageText(html,'https://example.org/#absent').anchor,undefined);
});
test('minified HTML unquoted id and href attributes work for official documentation',()=>{
 const r=pageText('<title>API</title><a href=#read>nav</a><p>unrelated</p><a id=read></a><p>Returns Buffer</p><a href=https://example.org/next>next</a>','https://example.org/api#read');
 assert.equal(r.anchor,'read');assert.ok(r.text.startsWith('Returns Buffer'));assert.ok(r.links.some(l=>l.url==='https://example.org/next'));
});
test('symbol find locates documentation section without requiring caller to guess exact fragment',()=>{
 const html='<main><p>'+('navigation '.repeat(4000))+'</p><dt id="pathlib.Path.read_text">Path.read_text</dt><dd>Returns decoded string</dd></main>';
 const r=pageText(html,'https://example.org/api',{find:'Path.read_text'});assert.equal(r.find_matched,true);assert.equal(r.anchor,'pathlib.Path.read_text');assert.ok(r.text.includes('Returns decoded string'));
});
