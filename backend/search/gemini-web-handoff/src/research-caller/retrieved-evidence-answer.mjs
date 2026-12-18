import {preparePreciseGroundedAnswer,checkGroundedAnswer} from './precise-grounded-answer.mjs';
import {webEvidenceState} from '../web-evidence-state.mjs';
import {requiredPublisher} from './primary-source-hints.mjs';
export {checkGroundedAnswer};
// Exact retrieved excerpts only. A draft citation must not discard other
// already-read sections needed to answer the same question.
export function selectRetrievedEvidence(body,question,{maxSources=6,pageChars=12000}={}){
 const domain=requiredPublisher(question),terms=[...new Set((question.match(/[A-Za-z_][A-Za-z0-9_.]*/g)||[]).map(s=>s.toLowerCase()).filter(s=>!['node.js','node','js','python','official','documentation'].includes(s)))];
 const score=text=>{const t=text.toLowerCase();return terms.reduce((n,w)=>n+(t.includes(w)?Math.min(w.length,12):0),0);};
 let pages=webEvidenceState(body).uniquePages.map((p,index)=>{
  let official=false;try{const h=new URL(p.url).hostname;official=!!domain&&(h===domain||h.endsWith('.'+domain));}catch{}
  const segments=(p.segments?.length?p.segments:[{scope:'',offset:0,text:p.text}]).map((s,i)=>({...s,index:i,rank:(s.scope?100:0)+score(s.scope+' '+s.text)})).sort((a,b)=>b.rank-a.rank||b.index-a.index);
  return {p,index,segments,official,relevance:score(segments.map(s=>s.scope+' '+s.text).join(' ')),rank:(official?1000:0)+Math.max(...segments.map(s=>s.rank))};
 });
 const relevantOfficial=pages.filter(p=>p.official&&p.relevance>=Math.min(8,Math.max(1,...terms.map(t=>t.length))));
 if(relevantOfficial.length)pages=relevantOfficial;
 pages.sort((a,b)=>b.rank-a.rank||b.index-a.index);pages=pages.slice(0,maxSources);
 return pages.map(({p,segments})=>{
  const chosen=segments.slice(0,6),per=Math.floor(pageChars/Math.max(chosen.length,1));
  const text=chosen.map(s=>{
   const fragment=s.text.slice(0,per);
   return '[retrieved excerpt; scope='+JSON.stringify(s.scope||'page')+'; offset='+s.offset+']\n'+fragment+(fragment.length<s.text.length?'\n[excerpt continues; omitted here]':'');
  }).join('\n\n');
  return {url:p.url,text,truncated:!!p.truncated,retrieval_scopes:chosen.map(s=>({scope:s.scope,offset:s.offset})),text_total_chars:p.text_total_chars??null};
 });
}
export function prepareRetrievedGroundedAnswer(body,result,options){
 const request=preparePreciseGroundedAnswer(body,result,options);if(!request)return null;
 const data=JSON.parse(request.messages[1].content),sources=selectRetrievedEvidence(body,data.question);if(!sources.length)return null;
 request.messages[1].content=JSON.stringify({question:data.question,sources});
 request.response_format.json_schema.schema.properties.source_ids.items.enum=sources.map((_,i)=>i);
 request.messages[0].content+=' The excerpts may include several actually retrieved sections or documentation versions. Use the sections that support each requested fact; an earlier draft citation is not a restriction on the evidence. Do not combine contradictory versions or call an older version current without evidence. Excerpt scope labels are navigation metadata, not factual claims. A truncated excerpt may end in the middle of a sentence. Never complete a cut-off statement from memory or broaden it: if a requested fact depends on that incomplete statement, say the evidence is incomplete. An overall truncated page may still support facts fully stated in complete retrieved paragraphs.';
 return request;
}
