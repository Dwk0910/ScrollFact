import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import ts from 'typescript';
import vm from 'node:vm';
const mod={exports:{}};
vm.runInNewContext(ts.transpileModule(fs.readFileSync(new URL('../src/reader/contextPresentation.ts',import.meta.url),'utf8'),{compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText,{module:mod,exports:mod.exports,Intl});
const {contextPresentation,explanationBlocks}=mod.exports;
const card={id:'c1',kind:'condition',heading:'예약의 조건',anchor:{sourceId:'p1',quote:'예약 가능'},related:[{sourceId:'p2',quote:'회원만 가능'}],explanation:'예약은 가능합니다. 다만 회원만 가능합니다.',boundary:'주말에 한합니다.'};
test('recovery explanations stay separate and exact duplicates do not accumulate',()=>{
 const original=JSON.stringify(card);
 const result=contextPresentation([card,{...card,id:'c2',explanation:'예약은 가능합니다.  다만 회원만 가능합니다.'},{...card,id:'c3',explanation:'추가 조건이 있습니다.',boundary:'평일은 제외합니다.',related:[{sourceId:'p3',quote:'평일 제외'}]}]);
 assert.equal(result.length,1);assert.equal(result[0].card.explanation,card.explanation);
 assert.equal(result[0].additions.length,1);assert.equal(result[0].additions[0].boundary,'평일은 제외합니다.');
 assert.equal(result[0].card.related.length,2);assert.equal(JSON.stringify(card),original);
});
test('sentence layout preserves qualifying sentences, numbers and Markdown structures',()=>{
 const text='비용은 3.5억 원입니다. 다만 전체 비용은 아닙니다.\n\n나머지는 추산하지 않았습니다.';
 const blocks=explanationBlocks(text);
 assert.equal(blocks.length,3);assert.equal(blocks.join(' '),text.replace(/\s+/g,' '));
 const table='| 조건 | 대상 |\n| --- | --- |\n| 주말 | 회원 |';
 assert.equal(explanationBlocks(table)[0],table);
 const list='- 주말만 가능\n- 회원만 가능';assert.equal(explanationBlocks(list)[0],list);
});
