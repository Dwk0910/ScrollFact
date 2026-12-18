import {webPayload} from './web-payload.mjs';
export function canonicalWebURL(value){try{const u=new URL(value);if(u.protocol!=='https:'||u.username||u.password)return null;u.hash='';return u.href;}catch{return null;}}
export function webEvidenceState(body){
 const start=body.messages.findLastIndex(m=>m.role==='user');const calls=new Map(),pages=new Map(),sources=new Map(),events=[];
 for(const m of body.messages.slice(start+1)){
  for(const c of m.tool_calls||[])calls.set(c.id,c.function||{});
  if(m.role!=='tool')continue;
  const c=calls.get(m.tool_call_id);if(!c||!/(?:^|_)(web_search|read_page|browser_open|browser_follow)$/.test(c.name||''))continue;
  let args={};try{args=JSON.parse(c.arguments||'{}');}catch{}
  const data=webPayload(m.content),isSearch=/(?:^|_)web_search$/.test(c.name),candidates=isSearch?(data?.pages||[]):[data],newPages=[],failed=[];
  for(const p of candidates){
   const url=canonicalWebURL(p?.url||args.url);
   if(!p||p.error||!url||typeof p.text!=='string'||!p.text.trim()){if(url)failed.push(url);continue;}
   const aliases=new Set([url]);
   // A redirect is evidence for both the requested URL and final URL, but
   // arbitrary links appearing inside a page never count as having been read.
   if(!isSearch){const requested=canonicalWebURL(args.url);if(requested)aliases.add(requested);}
   if(p.requested_url){const requested=canonicalWebURL(p.requested_url);if(requested)aliases.add(requested);}
   const oldPage=pages.get(url),offset=Number.isSafeInteger(p.text_offset)?p.text_offset:0;
   const scope=p.anchor||p.find||args.find||(()=>{try{return new URL(args.url||p.url).hash;}catch{return '';}})()||'';
   const old=oldPage?.segments?.find(s=>s.offset===offset&&(s.scope||'')===scope)||(!oldPage?.segments&&offset===0?oldPage:null);
   const clipped=text=>/(?:tokens?|characters?)\s+truncated|truncated\s+(?:tokens?|characters?)/i.test(text);
   // Native Codex truncates historical tool output at different token limits.
   // Shortening the same retrieved page is not newly discovered evidence.
   const sameClippedPage=old&&(clipped(old.text)||clipped(p.text)||old.text.startsWith(p.text));
   if(!old||(old.text!==p.text&&!sameClippedPage))newPages.push(url);
   const source=sameClippedPage&&(!clipped(old.text)||old.text.length>p.text.length)?old:p;
   const segments=[...(oldPage?.segments||[])].filter(s=>s.offset!==offset||(s.scope||'')!==scope);segments.push({scope,offset,text:source.text});segments.sort((a,b)=>a.offset-b.offset);
   const page={...p,url,segments,text:segments.map(s=>s.text).join('\n[separate retrieved excerpt]\n'),aliases:[...new Set([...(oldPage?.aliases||[]),...aliases])]};for(const alias of page.aliases)pages.set(alias,page);
  }
  for(const source of data?.sources||[]){const url=canonicalWebURL(source.url);if(url)sources.set(url,{...source,url});}
  events.push({isSearch,args,data,newPages,failed});
 }
 const uniquePages=[...new Set(pages.values())];
 return {start,pages,uniquePages,sources,events};
}
