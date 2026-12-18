import {readFileSync,realpathSync} from 'node:fs';
import {resolve,relative,isAbsolute} from 'node:path';
import {inspectSvgLayout} from './svg-layout-contained.mjs';
export async function prepareSvgRepair(body,result,workspace,onEvent=()=>{}) {
 const msg=result?.choices?.[0]?.message;
 if(!msg?.content||msg.tool_calls?.length)return null;
 const requests=body.messages.filter(m=>m.role==='user').map(m=>typeof m.content==='string'?m.content:(m.content||[]).map(p=>p.text||'').join('\n')).join('\n');
 if(!/(순서도|flowchart)/i.test(requests))return null;
 const links=[...msg.content.matchAll(/\[[^\]]*\]\(([^)]+\.html)\)/gi)].slice(0,2);
 const problems=[];
 for(const match of links){
  let file;
  try{file=realpathSync(resolve(workspace,decodeURIComponent(match[1])));const rel=relative(realpathSync(workspace),file);if(rel.startsWith('..')||isAbsolute(rel))continue;}catch{continue;}
  const html=readFileSync(file,'utf8');if(!/<svg\b/i.test(html))continue;
  const evidence=await inspectSvgLayout(html,{requireReadRetry:/(실패|fail)/i.test(requests)&&/(재검색|re.?search|search again)/i.test(requests)});
  onEvent({kind:'svg_layout_evidence',file,coverage:evidence.coverage,checked_edges:evidence.checkedEdges,errors:evidence.errors});
  for(const error of evidence.errors)problems.push({file,error});
 }
 if(!problems.length)return null;
 return {...body,tools:(body.tools||[]).filter(t=>/exec_command|apply_patch/.test(t.function?.name||'')),tool_choice:'required',messages:[...body.messages,{role:'system',content:'The saved HTML flowchart was rendered and its arrow geometry checked. Correct these observed defects in the SAME file before claiming completion: '+JSON.stringify(problems)+'. Coordinates are rendered page pixels; use the path text to locate the SVG element. Read the current file, fix the actual connectors/branches (not just the captions), preserve every user-requested invariant including the original title when preservation was requested, and return its link. Before finishing, compare the saved file with each explicit user requirement; a successful file write alone is not task completion. Do not search or regenerate unrelated work.'}]};
}
