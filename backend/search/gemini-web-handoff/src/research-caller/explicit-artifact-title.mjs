import {readFileSync,realpathSync} from 'node:fs';
import {resolve,relative,isAbsolute} from 'node:path';
export function requestedArtifactTitle(text){
 const quoted=/제목(?:을|은)?\s*["“'「]([^"”'」\n]{1,120})["”'」](?:으로|로)?\s*(?:바꾸|바꿔|변경|설정)/.exec(text)||/title\s+to\s*["']([^"'\n]{1,120})["']/i.exec(text);
 if(quoted)return quoted[1].trim();
 const plain=/제목을\s+([^.!?\n]{1,80}?)(?:으로|로)\s*(?:바꾸|바꿔|변경)/.exec(text);
 return plain?.[1].trim()||null;
}
export function prepareExplicitArtifactTitle(body,result,workspace){
 const msg=result?.choices?.[0]?.message;if(!msg?.content||msg.tool_calls?.length)return null;
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const text=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');
 const expected=requestedArtifactTitle(text);if(!expected)return null;
 const links=[...msg.content.matchAll(/\[[^\]]*\]\(([^)]+\.html)\)/gi)];const errors=[];
 for(const link of links){
  try{
   const file=realpathSync(resolve(workspace,decodeURIComponent(link[1]))),rel=relative(realpathSync(workspace),file);
   if(rel.startsWith('..')||isAbsolute(rel))continue;
   const html=readFileSync(file,'utf8');
   const title=html.match(/<title(?:\s[^>]*)?>([^]*?)<\/title>/i)?.[1]?.replace(/\s+/g,' ').trim();
   if(title!==expected)errors.push({file,expected,actual:title||null});
  }catch{}
 }
 if(!errors.length)return null;
 return {...body,tool_choice:'required',tools:(body.tools||[]).filter(t=>/exec_command|apply_patch/.test(t.function?.name||'')),messages:[...body.messages,{role:'system',content:'The user explicitly supplied the new document title. Apply that exact value in the existing HTML document title, without adding a suffix or changing other requested content. Verified title mismatch data: '+JSON.stringify(errors)+'. Use a focused local edit, preserve the diagram and table, and return the same file link.'}]};
}

export function prepareTitleInvariant(body){
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const text=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');
 if(!/\.html\b/i.test(text))return body;
 const replacement=requestedArtifactTitle(text);
 const preserved=/기존\s*제목\s+([^.!?\n]{1,80}?)(?:은|는)\s*유지/.exec(text)?.[1]?.trim();
 const expected=replacement||preserved;if(!expected)return body;
 return {...body,messages:[...body.messages,{role:'system',content:'Explicit user-specified HTML title invariant: '+JSON.stringify(expected)+'. '+(replacement?'Set the document title to this exact value.':'Preserve this exact document title and existing matching visible heading.')+' Do not paraphrase it or add a suffix. This title is display metadata, not an additional workflow step. Preserve unrelated content and apply only the requested change.'}]};
}
