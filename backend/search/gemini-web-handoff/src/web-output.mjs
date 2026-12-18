// Bound the serialized MCP result before native history truncation can break JSON.
// Text is an exact contiguous excerpt, never a paraphrase. read_page(offset)
// retrieves subsequent portions when a missing fact lies outside this excerpt.
const bytes=x=>Buffer.byteLength(JSON.stringify(x),'utf8');
const shorten=(s,n)=>Array.from(String(s)).slice(0,n).join('');
export function compactWebOutput(value,maxBytes=8000){
 if(!value||typeof value!=='object')return value;
 const result=structuredClone(value),pages=Array.isArray(result.pages)?result.pages:(typeof result.text==='string'?[result]:[]);
 for(const p of pages){
  if(typeof p.text!=='string')continue;
  p.text_offset=Number.isSafeInteger(p.text_offset)?p.text_offset:0;
  p.text_total_chars=p.text_total_chars||p.text_offset+p.text.length;
  if(Array.isArray(p.links)){p.links_omitted=Math.max(0,p.links.length-10);p.links=p.links.slice(0,10);}
 }
 if(Array.isArray(result.sources))result.sources=result.sources.slice(0,6).map(s=>({...s,...(typeof s.snippet==='string'?{snippet:shorten(s.snippet,240)}:{})}));
 for(let i=0;bytes(result)>maxBytes-512&&i<200;i++){
  const linked=pages.filter(p=>p.links?.length>3).sort((a,b)=>b.links.length-a.links.length)[0];
  if(linked){linked.links.pop();linked.links_omitted=(linked.links_omitted||0)+1;continue;}
  const p=pages.filter(p=>typeof p.text==='string'&&p.text.length>180).sort((a,b)=>b.text.length-a.text.length)[0];
  if(p){p.text=shorten(p.text,Math.max(180,Math.floor(Array.from(p.text).length*0.8)));p.truncated=true;p.next_offset=p.text_offset+p.text.length;continue;}
  if(typeof result.summary==='string'&&result.summary.length>180){result.summary=shorten(result.summary,Math.floor(result.summary.length*0.7));continue;}
  if(result.sources?.length>2){result.sources.pop();continue;}
  break;
 }
 for(const p of pages)if(typeof p.text==='string'&&p.text_offset+p.text.length<p.text_total_chars){p.truncated=true;p.next_offset=p.text_offset+p.text.length;}
 if(pages.some(p=>p.next_offset!==undefined))result.excerpt_note='Exact source excerpts, not complete pages. If seeking a specific API symbol, heading or phrase, call read_page with find set to that symbol/phrase (or use its exact URL #fragment) before paging. For sequential reading, pass next_offset as offset and preserve the same find or URL #fragment. Offsets are relative to that same selected section. Do not infer facts from omitted text.';
 return result;
}
