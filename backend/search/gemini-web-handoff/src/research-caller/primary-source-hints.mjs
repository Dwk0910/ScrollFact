import {preparePrimarySourceRequest as original} from '../primary-source-request.mjs';
export function requiredPublisher(question){
 if(!/공식\s*(문서|발표|사이트|원문|자료)|official\s+(documentation|docs|source|announcement|website)/i.test(question))return null;
 return /\bNode\.?js\b/i.test(question)?'nodejs.org':/\bPython\b/i.test(question)?'python.org':null;
}
export function preparePrimarySourceRequest(body){
 body=original(body);const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const q=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');const domain=requiredPublisher(q);
 if(!domain)return body;
 body=preferKnownModulePage(body,q);
 return {...body,messages:[...body.messages,{role:'system',content:'For this question, official runtime documentation means a retrieved page on '+domain+' or its subdomains. Another publisher is supplementary, not a replacement. Prefer reading the relevant maintainer documentation URL with find or a section fragment rather than repeatedly searching for the same API. A known documentation URL may be tried directly as a navigation candidate, but is evidence only after a successful read. Preserve conditions and exceptions when summarizing the retrieved section.'}]};
}

// A canonical navigation candidate is not evidence until read_page succeeds.
// Apply once per user turn; failed reads leave search available on the next step.
export function preferKnownModulePage(body,question){
 if(!/\bPython\b/i.test(question)||!/공식\s*문서|official\s+(?:documentation|docs)/i.test(question))return body;
 if(/순서도|다이어그램|flowchart|diagram|검색하지|탐색하지|do not (?:browse|search)/i.test(question))return body;
 const module=/\b(functools|asyncio|pathlib|itertools|collections|dataclasses|argparse|datetime|unittest|json|re)\b/.exec(question)?.[1];
 if(!module||body.tool_choice==='none')return body;
 const lastUser=body.messages.findLastIndex(m=>m.role==='user');
 if(body.messages.slice(lastUser+1).some(m=>m.role==='tool'||m.role==='assistant'))return body;
 const tool=(body.tools||[]).find(t=>/(?:^|_)read_page$/.test(t.function?.name||'')&&t.function?.parameters?.properties?.url);
 if(!tool)return body;
 const url='https://docs.python.org/3/library/'+module+'.html';
 const chosen=structuredClone(tool);chosen.function.parameters.properties.url={...chosen.function.parameters.properties.url,enum:[url]};
 return {...body,tools:body.tools.map(t=>t===tool?chosen:t),tool_choice:{type:'function',function:{name:tool.function.name}},messages:[...body.messages,{role:'system',content:'Read this canonical documentation navigation candidate first: '+url+'. It is NOT evidence until the read succeeds. Use find for a requested symbol when useful. If this page fails or lacks the requested evidence, search or read additional sources normally. No search-count limit is imposed.'}]};
}
