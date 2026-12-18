import {webPayload} from './web-payload.mjs';
import {webEvidenceState,canonicalWebURL} from './web-evidence-state.mjs';
const names=s=>[...String(s||'').matchAll(/[가-힣A-Za-z0-9]+(?:초등학교|중학교|고등학교|대학교)/g)].map(m=>m[0]);
export function schoolTarget(body){
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const q=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join(' ');
 const targets=[...new Set(names(q))];
 // Comparisons and generic descriptions must not be forced into one identity.
 return targets.length===1&&/일정|급식|시간표|학사|입학|공지/.test(q)?targets[0]:null;
}
export function matchesSchool(page,target){
 const titleNames=names(page?.title);
 if(titleNames.length&&(!titleNames.includes(target)||titleNames.some(n=>n!==target)))return false;
 return names(String(page?.title||'')+' '+String(page?.text||'')).includes(target);
}
export function prepareSourceIdentity(body,onEvent=()=>{}){
 const target=schoolTarget(body);if(!target)return body;
 const start=body.messages.findLastIndex(m=>m.role==='user');const calls=new Map();let excluded=0;
 const messages=body.messages.map((m,i)=>{
  if(i<=start)return m;
  for(const c of m.tool_calls||[])calls.set(c.id,c.function?.name||'');
  if(m.role!=='tool'||!/(?:^|_)(read_page|web_search|browser_open|browser_follow)$/.test(calls.get(m.tool_call_id)||''))return m;
  const data=webPayload(m.content);if(!data)return m;
  const reject=p=>p&&!p.error&&typeof p.text==='string'&&!matchesSchool(p,target);
  let filtered;
  if(Array.isArray(data.pages)){
   const rejected=data.pages.filter(reject);excluded+=rejected.length;
   if(!rejected.length)return m;
   filtered={...data,pages:data.pages.filter(p=>!reject(p)),identity_warning:'Some read pages were excluded: requested school identity was not established. Search results remain navigation candidates, not evidence.',excluded_urls:rejected.map(p=>p.url)};
  }else if(reject(data)){
   excluded++;filtered={error:'source_identity_unverified',url:data.url,requested_school:target,message:'This page does not establish the requested school identity. Do not use its schedule. Find the exact school and read its source.'};
  }else return m;
  return {...m,content:JSON.stringify(filtered)};
 });
 if(excluded)onEvent({kind:'source_identity_excluded',count:excluded});
 messages.push({role:'system',content:'Source identity check: requested school is '+target+'. Use only pages for this exact school; a middle school is not a high school and similarly named schools are different. Match municipality/address when available; if ambiguous, ask which school. Search snippets are navigation candidates only. Verify the requested date/year in the actual schedule; a monthly list does not prove today has an event. Excluded pages are not evidence. Search/read a correct source when needed; if no verified evidence is available, say so without inventing dates. Briefly explain a meaningful change of approach before the next tool call, for example excluding a different school. Do not describe tool actions as completed before they complete.'});
 return {...body,messages};
}
export function enforceSourceIdentity(body,result,onEvent=()=>{}){
 const target=schoolTarget(body),m=result?.choices?.[0]?.message;
 if(!target||!m?.content||m.tool_calls?.length)return result;
 const state=webEvidenceState(body),matched=state.uniquePages.filter(p=>matchesSchool(p,target));
 const urls=[...m.content.matchAll(/https?:\/\/[^\s)<>]+/g)].map(x=>canonicalWebURL(x[0]));
 const allowed=new Set(matched.flatMap(p=>p.aliases||[p.url]).map(canonicalWebURL));
 const wrongCitation=urls.some(url=>!allowed.has(url));
 if(matched.length&&!wrongCitation)return result;
 onEvent({kind:'source_identity_unverified'});
 const copy=structuredClone(result);
 copy.choices[0].message.content=`${target}의 요청하신 정보를 확인할 수 있는 원문 근거를 확보하지 못했습니다. 다른 학교 자료나 검색 요약으로 일정을 대신 안내하지 않겠습니다. 학교 공식 홈페이지 주소나 지역을 알려주시면 대상을 확인해 다시 찾아보겠습니다.`;
 return copy;
}
