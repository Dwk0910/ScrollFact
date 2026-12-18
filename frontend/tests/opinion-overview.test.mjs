import test from 'node:test';import assert from 'node:assert/strict';import fs from 'node:fs';import ts from 'typescript';import vm from 'node:vm';
const mod={exports:{}};vm.runInNewContext(ts.transpileModule(fs.readFileSync(new URL('../src/reader/opinionOverview.ts',import.meta.url),'utf8'),{compilerOptions:{module:ts.ModuleKind.CommonJS}}).outputText,{module:mod,exports:mod.exports});const {opinionOverview}=mod.exports;
const g=(label,overview,n,target='학습실 확대')=>({label,overview,target:overview?target:undefined,entries:Array.from({length:n},(_,i)=>({blockId:label+i,quote:'원문',reason:'해석'}))});
test('article-specific categories replace fixed support and opposition labels',()=>{const o=opinionOverview([g('주말 개방','주말·야간 확대 요구',7),g('야간 개방','주말·야간 확대 요구',3),g('인력 먼저','인력 확보 우선',4),{...g('잡담',undefined,12),stance:'off_topic'}]);assert.equal(o.classified,14);assert.equal(o.order.length,2);assert.equal(o.info[o.order[0]].label,'주말·야간 확대 요구');assert.equal(o.counts[o.order[0]],10);assert.equal(o.counts.off_topic,12)});
test('legacy fixed labels do not fabricate a new AI taxonomy',()=>{const o=opinionOverview([{...g('확대 찬성',undefined,3),stance:'support',target:'확대'},g('주제와 무관',undefined,12)]);assert.equal(o.counts.unclassified,3);assert.equal(o.counts.off_topic,12);assert.equal(o.classified,0)});
test('different topics cannot be combined in one distribution',()=>{const o=opinionOverview([g('찬성','주말 확대',2),g('찬성','선착순 유지',3,'입장 방식')]);assert.equal(o.classified,0);assert.equal(o.counts.unclassified,5)});
test('explicit off-topic variants are gray and outside the denominator',()=>{const o=opinionOverview([g('무관한 반복·광고성 댓글',undefined,6),g('주제와 무관한 잡담',undefined,4),g('인프라 부족 지적에 회의적 태도',undefined,5)]);assert.equal(o.counts.off_topic,10);assert.equal(o.counts.unclassified,5)});

test('AI가 무관 묶음을 일반 overview로 반환해도 회색 하단에 표시한다',()=>{
 const result=opinionOverview([{label:'광고',overview:'비관련·종교·광고',target:'학교 정책',entries:[{blockId:'c1',quote:'광고',reason:'광고'}]}]);
 assert.equal(result.counts.off_topic,1);assert.equal(result.classified,0);assert.equal(result.order.length,0);
})

test('판단 보류는 많은 경우에도 회색 별도 묶음이며 질문과 비판은 정상 관점이다',()=>{
 const o=opinionOverview([g('방향 불명','판단 보류',20),g('공개 요구','근거 공개 요구',3),g('지원금 문의','지원 성격에 대한 질문·설명',2),g('시행 유보 요구','시행 보류 요구',1)]);
 assert.equal(o.counts.undetermined,20);assert.equal(o.info.undetermined.color,'#98a2b3');assert.equal(o.classified,6);
 assert.equal(o.order.length,3);assert.ok(o.order.every(key=>o.info[key].label!=='판단 보류'));
 const legacy=opinionOverview([g('짧은 반응으로 입장을 확정하기 어려움','질문·설명·판단 유보',2),g('지분 질문','질문·설명·판단 유보',1)]);
 assert.equal(legacy.counts.undetermined,2);assert.equal(legacy.classified,1);
});
