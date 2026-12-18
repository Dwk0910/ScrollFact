import {canonicalWebURL} from './web-evidence-state.mjs';
import {webPayload} from './web-payload.mjs';
// Preserve model text. Add a clearly labelled list of pages actually read when
// the answer omitted all source links. This is provenance, not fact checking.
export function addReadPageSources(body,result){
 const message=result?.choices?.[0]?.message;
 if(!message||message.tool_calls?.length||typeof message.content!=='string'||!message.content.trim())return result;
 const calls=new Map(),pages=new Map();
 const start=body.messages.findLastIndex(m=>m.role==='user');
 for(const m of body.messages.slice(start+1)){
  for(const c of m.tool_calls||[])calls.set(c.id,c.function?.name||'');
  if(m.role!=='tool'||!/(?:^|_)(read_page|browser_open|browser_follow|web_search)$/.test(calls.get(m.tool_call_id)||''))continue;
  const data=webPayload(m.content);
  const candidates=/(?:^|_)web_search$/.test(calls.get(m.tool_call_id)||'')?(data?.pages||[]):[data];
  for(const page of candidates){
   if(page&&!page.error&&page.url&&typeof page.text==='string'){
    try{const u=new URL(page.url);if(u.protocol==='https:'&&!u.username&&!u.password)pages.set(u.href,{title:String(page.title||u.hostname),text:page.text});}catch{}
   }
  }
 }
 if(!pages.size)return result;
 const copy=structuredClone(result);
 const versions=[...message.content.matchAll(/\bv?(\d+\.\d+\.\d+)\b/g)].map(m=>m[1]);
 const exact=[...pages].filter(([url,p])=>versions.some(v=>url.includes(v)||url.includes(v.replaceAll('.',''))));
 const cited=new Set([...message.content.matchAll(/https:\/\/[^\s)<>]+/g)].map(m=>canonicalWebURL(m[0])));
 const selected=exact.length?exact.filter(([url])=>!message.content.includes(url)):[...pages.keys()].some(url=>cited.has(canonicalWebURL(url)))?[]:[...pages].slice(-2);
 if(!selected.length)return result;
 const links=selected.map(([url,{title}])=>`[${title.replace(/[\[\]\\\r\n]/g,' ').slice(0,70)}](${url.replace(/\(/g,'%28').replace(/\)/g,'%29')})`);
 copy.choices[0].message.content+='\n\n확인한 페이지\n'+links.map(link=>'- '+link).join('\n');
 return copy;
}
