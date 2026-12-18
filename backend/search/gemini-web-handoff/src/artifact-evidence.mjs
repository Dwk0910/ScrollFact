import {readFileSync,realpathSync} from 'node:fs';
import {resolve,relative,isAbsolute} from 'node:path';

function originalTitle(body,filename){
 const calls=new Map();
 for(const m of body.messages){
  for(const c of m.tool_calls||[])calls.set(c.id,c);
  if(m.role!=='tool')continue;
  const c=calls.get(m.tool_call_id);let a;try{a=JSON.parse(c?.function?.arguments||'{}');}catch{continue;}
  const cmd=a.cmd||a.command||'';
  if(!cmd.includes(filename)||!/\bcat\b|Get-Content/i.test(cmd)||/[>|]/.test(cmd))continue;
  const output=typeof m.content==='string'?m.content:JSON.stringify(m.content);
  const title=output.match(/<title(?:\s[^>]*)?>([^]*?)<\/title>/i)?.[1];
  if(title)return {title:title.replace(/\s+/g,' ').trim(),heading:output.match(/<h1(?:\s[^>]*)?>([^]*?)<\/h1>/i)?.[1]?.replace(/<[^>]*>/g,'').replace(/\s+/g,' ').trim()};
 }
 return null;
}

// Validate only the explicitly supported web-workflow artifact contract.
// Source content is data: no scripts are executed by this check.
export function prepareArtifactEvidence(body,result,workspace=process.cwd()){
 const msg=result?.choices?.[0]?.message;if(!msg?.content||msg.tool_calls?.length)return null;
 const u=body.messages.findLast(m=>m.role==='user')?.content;
 const text=typeof u==='string'?u:(u||[]).map(p=>p.text||'').join('\n');
 if(!/(순서도|flowchart)/i.test(text)||!/(웹|검색|web|search)/i.test(text))return null;
 const errors=[],links=[...msg.content.matchAll(/\[[^\]]*\]\(([^)]+\.html)\)/gi)];
 if(!links.length)errors.push('Return a Markdown link to the actual generated HTML file.');
 const named=[...new Set([...text.matchAll(/[\p{L}\p{N}_./\\:-]+\.html/gu)].map(m=>m[0]))];
 if(named.length===1&&/수정|보완|고쳐|\b(?:modify|edit|update|fix)\b/i.test(text)){
  const expected=resolve(workspace,named[0]);
  if(!links.some(m=>resolve(workspace,decodeURIComponent(m[1]))===expected)){
   errors.push('Modify the explicitly requested existing file '+JSON.stringify(named[0])+' in place and link that same file; a differently named new file does not fulfill this edit request.');
   links.push([null,named[0]]);
  }
 }
 for(const m of links){
  try{const target=realpathSync(resolve(workspace,decodeURIComponent(m[1]))),rel=relative(realpathSync(workspace),target);if(rel.startsWith('..')||isAbsolute(rel))throw Error('outside workspace');
   const html=readFileSync(target,'utf8');
   if(named.length===1&&/(?:기존\s*)?제목[^.!?\n]{0,80}(?:유지|그대로)|(?:keep|preserve)[^.!?\n]{0,60}title/i.test(text)&&!/제목[^.!?\n]{0,50}(?:바꾸|바꿔|변경)/i.test(text)){
    const original=originalTitle(body,named[0]),expectedTitle=original?.title;
    const currentTitle=html.match(/<title(?:\s[^>]*)?>([^]*?)<\/title>/i)?.[1]?.replace(/\s+/g,' ').trim();
    const currentHeading=html.match(/<h1(?:\s[^>]*)?>([^]*?)<\/h1>/i)?.[1]?.replace(/<[^>]*>/g,'').replace(/\s+/g,' ').trim();
    if(original?.heading===expectedTitle&&expectedTitle&&currentHeading!==expectedTitle)errors.push('Restore the original visible h1 heading '+JSON.stringify(expectedTitle)+'. Preserving only the browser-tab title while changing the visible title does not preserve the requested title.');
    if(expectedTitle&&currentTitle!==expectedTitle)errors.push('Restore the original document title '+JSON.stringify(expectedTitle)+'. The user explicitly requested preserving it; the earlier read of this same file confirms the original title.');
   }

   if(!/<(?:html|svg)\b/i.test(html))errors.push('Linked file must contain an HTML/SVG diagram.');
   if(/표|table/i.test(text)&&!/<table\b/i.test(html))errors.push('Include the requested stage/role table inside the HTML artifact.');
   const visible=html.replace(/<!--[^]*?-->/g,'').replace(/<(?:script|style)\b[^]*?<\/(?:script|style)>/gi,'').replace(/<[^>]*>/g,' ').replace(/\s+/g,' ');
   const diagrams=[...html.matchAll(/<svg\b[^]*?<\/svg>|<(?:pre|div)\b[^>]*class=["'][^"']*mermaid[^"']*["'][^>]*>[^]*?<\/(?:pre|div)>/gi)].map(m=>m[0]).join('\n');
   const diagramVisible=(diagrams||html.replace(/<table\b[^]*?<\/table>/gi,'')).replace(/<!--[^]*?-->/g,'').replace(/<(?:script|style)\b[^]*?<\/(?:script|style)>/gi,'').replace(/<[^>]*>/g,' ').replace(/\s+/g,' ');
   // Labels may be separate SVG text nodes far apart in document order.
   // Presence is a coarse omission check, not a geometric validation claim.
   const hasFailureLabel=/(실패|불가|fail)/i.test(diagramVisible)||(/(?:성공|success)\s*\?/i.test(diagramVisible)&&/\bno\b|아니오|아니요/i.test(diagramVisible)&&/재검색|retry|re-search/i.test(diagramVisible));
   if(!/(읽기|접근|read)/i.test(diagramVisible)||!hasFailureLabel)errors.push('Draw an explicit source-read failure branch in the diagram itself, with an outgoing edge from read_page to retry. Mentioning it only in the role table does not satisfy this requirement.');
   if(/예산|한도|제한|budget|limit|최대\s*\d+\s*회/i.test(text)){
    const count=text.match(/최대\s*(\d+)\s*회/)?.[1];
    const hasLimit=count?new RegExp('(?:^|[^0-9])'+count+'\\s*회').test(diagramVisible):/(예산|한도|제한|budget|limit|maximum|\d+\s*(?:회|retries|attempts))/i.test(diagramVisible);
    const hasEnd=/(종료|소진|초과|확인\s*불가|stop|exhaust|unverified|end)/i.test(diagramVisible);
    if(!hasLimit||!hasEnd)errors.push('Show the requested retry limit and a distinct limited/unverified ending in the diagram. Labels may be separate; connect the limit-exceeded branch to that ending.');
   }
  }catch{errors.push('The linked HTML file must exist inside the current workspace.');}
 }
 if(!errors.length)return null;
 return {reason:'artifact_contract_incomplete',body:{...body,tools:(body.tools||[]).filter(t=>/exec_command|apply_patch/.test(t.function?.name||'')),tool_choice:'required',messages:[...body.messages,{role:'system',content:'Before claiming the artifact is complete, correct these verified omissions in the existing file using local tools: '+errors.join(' ')+' Do not search or recreate unrelated work. After editing, return the actual file link.'}]},errors};
}
