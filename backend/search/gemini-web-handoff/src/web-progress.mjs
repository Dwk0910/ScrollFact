// Detect lack of progress, not the number of searches. Read/navigation results
// reset the detector; a new user question has independent history.
import {webEvidenceState,canonicalWebURL} from './web-evidence-state.mjs';
export function prepareWebProgress(body){
 const {events}=webEvidenceState(body);
 const queries=new Set(),sets=new Map(),failedReads=new Set();let stalled=false,primaryUnread=false;
 for(const e of events){
  if(!e.isSearch){
   const newFailure=e.failed.some(url=>!failedReads.has(url));for(const url of e.failed)failedReads.add(url);
   // Re-reading the same page or repeating the same read error is not progress.
   if(e.newPages.length||newFailure){queries.clear();sets.clear();stalled=false;primaryUnread=false;}
   continue;
  }
  const {args,data}=e;
  const q=String(args.query||'').normalize('NFKC').trim().replace(/\s+/g,' ').toLowerCase();
  if(q&&queries.has(q))stalled=true;queries.add(q);
  const domains=(args.preferred_domains||[]).map(d=>String(d).toLowerCase().replace(/^www\./,''));
  const primary=url=>{try{const h=new URL(url).hostname.replace(/^www\./,'');return domains.some(d=>h===d||h.endsWith('.'+d));}catch{return false;}};
  const pages=(data?.pages||[]).filter(p=>p.text&&!p.error);
  const primaryPages=pages.filter(p=>primary(p.url));
  const relevant=primaryPages.length?primaryPages:pages;
  if(relevant.length){
   primaryUnread=false;
   if(!relevant.some(p=>e.newPages.includes(canonicalWebURL(p.url))))stalled=true;
   else{stalled=false;sets.clear();}
  }else if(data?.sources?.length&&domains.length){primaryUnread=data.sources.some(s=>primary(s.url));}
  if(data?.sources?.length){
   const key=[...new Set(data.sources.map(s=>canonicalWebURL(s.url)).filter(Boolean))].sort().join('\n');
   if(key){const n=(sets.get(key)||0)+1;sets.set(key,n);if(n>=3)stalled=true;}
  }
 }
 if(!stalled&&!primaryUnread)return null;
 const tools=(body.tools||[]).filter(t=>!/(?:^|_)web_search$/.test(t.function?.name||''));
 const allowed=new Set(tools.map(t=>t.function?.name));
 return {reason:primaryUnread?'primary_source_unread':'web_search_no_progress',body:{...body,tools,tool_choice:'auto',messages:[...body.messages,{role:'system',content:(primaryUnread?'A requested primary-domain source was found but has not been read. Read that source before another search; further searching becomes available after the read, including on read failure. ':'')+'Search progress rule: another search added no new retrieved primary-source evidence, repeated a query, or repeated the same source set. Do not repeat these searches or use shell alternatives to evade this guard. Read a relevant existing source using read_page/browser_open to establish what evidence is missing. Search becomes available after a genuinely new page result or the first failure of a new page; rereading unchanged pages is not progress. If the results are irrelevant or inaccessible, explain the limitation instead of inventing facts. Search snippets are not verified page contents.'}]},check(result){
  for(const c of result.choices?.[0]?.message?.tool_calls||[])if(!allowed.has(c.function?.name))throw Object.assign(Error('Repeated searches made no progress; inspect an existing source first.'),{status:409,classification:'web_search_no_progress'});
 }};
}

// A factual answer based on search must cross the evidence boundary: retrieving
// a snippet is not reading its source. This runs only on a proposed final answer,
// leaving intermediate searches unrestricted.
export function prepareWebEvidence(body,result){
 const message=result?.choices?.[0]?.message;
 if(!message||message.tool_calls?.length||!message.content?.trim())return null;
 const evidence=webEvidenceState(body),start=evidence.start;
 const urls=new Set(evidence.sources.keys()),readURLs=new Set(evidence.pages.keys());
 const pageTexts=evidence.uniquePages.map(p=>p.text);
 const claimText=message.content.replace(/https?:\/\/[^\s)<>]+/gi,'');
 const versions=[...claimText.matchAll(/\bv?(\d+\.\d+\.\d+)\b/g)].map(m=>m[1]);
 const missing=versions.filter(v=>!pageTexts.some(text=>text.includes(v)));
 // Regression: a version occurring in a page is not proof that it is current.
 // Scope this guard to explicit latest-version questions and supersession notices.
 const rawQuestion=body.messages[start]?.content;
 const question=typeof rawQuestion==='string'?rawQuestion:Array.isArray(rawQuestion)?rawQuestion.filter(p=>p.type==='text'||p.type==='input_text').map(p=>p.text||'').join('\n'):'';
 const latest=/최신|latest|newest/i.test(question);
 // Explicit current-release labels in retrieved pages take precedence over
 // major-series first-release dates. Do not infer 'latest' from version ordering.
 const labeled=[];
 if(latest)for(const text of pageTexts){
  const re=/\bv?(\d+\.\d+\.\d+)\s+Latest\s+(LTS|Release|Stable)\b/gi;
  for(const m of text.matchAll(re))if(!/LTS/i.test(question)||m[2].toUpperCase()==='LTS')labeled.push(m[1]);
 }
 const explicit=[...new Set(labeled)];
 if(explicit.length===1&&!versions.includes(explicit[0])){
  const expected=explicit[0];
  return {reason:'latest_patch_omitted',body:{...body,tools:[],tool_choice:'none',messages:[...body.messages,{role:'system',content:'Your proposed answer omits the exact current version explicitly labeled in a retrieved page: '+expected+'. Answer with this full version. A major-series first release date is not its patch release date. Include a date only if the retrieved source explicitly associates it with this exact version; otherwise say the date is not verified. Cite the actual retrieved source.'}]},check(r){const m=r?.choices?.[0]?.message;if(m?.tool_calls?.length||!String(m?.content||'').includes(expected))throw Object.assign(Error('Current patch version from the retrieved source was omitted.'),{status:409,classification:'web_evidence_conflict'});}};
 }
 const superseded=new Map();
 if(latest)for(const text of pageTexts)for(const m of text.matchAll(/\b(\d+\.\d+\.\d+)\s+has been superseded by\s+[^\d\n]{0,40}(\d+\.\d+\.\d+)\b/gi))superseded.set(m[1],m[2]);
 const stale=versions.filter(v=>superseded.has(v)&&!versions.includes(superseded.get(v)));
 if(stale.length){
  return {reason:'superseded_version_claim',body:{...body,tools:[],tool_choice:'none',messages:[...body.messages,{role:'system',content:'Your proposed latest-version answer contradicts a supersession notice in the retrieved source: '+JSON.stringify(stale.map(v=>({superseded:v,replaced_by:superseded.get(v)})))+'. Correct the answer using the already retrieved pages. Verify the release date for the replacement version; do not reuse the old release date. If current version/date cannot be established, explicitly say so. Cite the relevant retrieved page. Do not repeat the superseded version as the latest; no additional search is needed to notice this contradiction.'}]},check(r){
   const msg=r?.choices?.[0]?.message;const text=msg?.content||'';
   if(msg?.tool_calls?.length||!text.trim()||stale.some(v=>text.includes(v)&&!text.includes(superseded.get(v))))throw Object.assign(Error('The proposed latest version contradicts a retrieved supersession notice.'),{status:409,classification:'web_evidence_conflict'});
  }};
 }
 const unreadCitations=[];
 for(const m of message.content.matchAll(/\[[^\]]*\]\((https:\/\/[^)]+)\)/g)){
  try{const url=canonicalWebURL(m[1]);if(url&&!readURLs.has(url)){urls.add(url);unreadCitations.push(url);}}catch{}
 }
 if(!urls.size||(pageTexts.length>0&&!missing.length&&!unreadCitations.length))return null;
 if(unreadCitations.length){urls.clear();for(const url of unreadCitations)urls.add(url);}
 for(const url of readURLs)urls.delete(url);
 if(!urls.size)return null;
 // Prefer a source for the version actually claimed over an older release page.
 if(versions.length){const matching=[...urls].filter(url=>versions.some(v=>url.includes(v)||url.includes(v.replaceAll('.',''))));if(matching.length){urls.clear();for(const url of matching)urls.add(url);}}

 const tool=body.tools?.find(t=>/(?:^|_)read_page$/.test(t.function?.name||''));if(!tool)return null;
 const forced=structuredClone(tool);forced.function.parameters.properties.url={type:'string',enum:[...urls]};
 return {reason:'unverified_source_claim',body:{...body,tools:[forced],tool_choice:{type:'function',function:{name:tool.function.name}},messages:[...body.messages,{role:'system',content:'Your proposed answer uses search information not yet verified in a source page, or claims a version absent from pages already read. Before claiming official verification, read the most relevant primary source from the available URLs. Choose the source that verifies the requested fact, not merely the first search result. Use the required read_page tool now; no final answer yet. After reading, further search and navigation remain available. Cite the actual source in the final answer.'}]},check(r){
  const list=r.choices?.[0]?.message?.tool_calls||[];let args;try{args=JSON.parse(list[0]?.function?.arguments);}catch{}
  if(list.length!==1||list[0]?.function?.name!==tool.function.name||!urls.has(args?.url))throw Object.assign(Error('A source page must be read before claiming official verification.'),{status:409,classification:'web_source_not_read'});
 }};
}
