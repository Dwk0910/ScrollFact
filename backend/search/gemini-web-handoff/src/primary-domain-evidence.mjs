import {webEvidenceState} from './web-evidence-state.mjs';
// Narrow supported publisher contracts. Other subjects remain under normal
// evidence checks; this is not a guessed general domain allowlist.
export function preparePrimaryDomainEvidence(body,result){
 const message=result?.choices?.[0]?.message;if(!message?.content||message.tool_calls?.length)return null;
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const q=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');
 if(!/공식\s*(문서|발표|사이트|원문|자료)|official\s+(documentation|docs|source|announcement|website)/i.test(q))return null;
 const domain=/\bNode\.?js\b/i.test(q)?'nodejs.org':/\bPython\b/i.test(q)?'python.org':null;
 if(!domain)return null;
 const isPublisher=url=>{try{const h=new URL(url).hostname;return h===domain||h.endsWith('.'+domain);}catch{return false;}};
 const pages=webEvidenceState(body).uniquePages;
 const links=[...message.content.matchAll(/\[[^\]]*\]\((https:\/\/[^)]+)\)/g)].map(m=>m[1]);
 if(pages.some(p=>isPublisher(p.url)&&links.some(l=>l.split('#')[0]===p.url.split('#')[0])))return null;
 const tools=(body.tools||[]).filter(t=>/(?:^|_)(read_page|web_search|browser_open|browser_follow)$/.test(t.function?.name||''));
 if(!tools.length)return null;
 return {...body,tools,tool_choice:'required',messages:[...body.messages,{role:'system',content:'The user requested official evidence for a specific runtime. The proposed final answer has no retrieved and cited maintainer page from '+domain+'. A general web-standard reference or another publisher does not verify this runtime-specific official-documentation request. Read the relevant maintainer documentation section (use find or an exact URL fragment for the requested API), then answer with its supporting link. Preserve the user question. If the maintainer source cannot be retrieved, disclose that missing verification instead of claiming official confirmation.'}]};
}
