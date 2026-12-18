// Require a primary-domain selection only when the user explicitly requests
// official evidence. This does not initiate browsing for unrelated questions.
export function preparePrimarySourceRequest(body){
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const question=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');
 if(!/공식\s*(문서|발표|사이트|원문|자료)|official\s+(documentation|docs|source|announcement|website)/i.test(question))return body;
 const tools=(body.tools||[]).map(t=>{
  if(!/(?:^|_)web_search$/.test(t.function?.name||''))return t;
  const copy=structuredClone(t),schema=copy.function.parameters;
  if(!schema?.properties?.preferred_domains)return t;
  schema.required=[...new Set([...(schema.required||[]),'preferred_domains'])];schema.properties.preferred_domains.minItems=1;
  return copy;
 });
 return {...body,tools,messages:[...body.messages,{role:'system',content:'The user explicitly requests official evidence. When using web_search, supply preferred_domains for the actual publisher/maintainer, not a tutorial aggregator. Open the relevant original documentation section (use read_page find for long API docs). A documentation homepage or third-party tutorial does not establish the requested API fact. Cite primary pages actually retrieved; if they cannot be read, explain the missing verification rather than claiming official confirmation.'}]};
}
