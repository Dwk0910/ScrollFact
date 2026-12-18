import {compactWebOutput} from './gemini-web-handoff/src/web-output.mjs';
import {canonicalWebURL} from './gemini-web-handoff/src/web-evidence-state.mjs';

const bytes=value=>Buffer.byteLength(JSON.stringify(value),'utf8');
// Preserve tool-call pairs and exact, explicitly bounded excerpts. This is a wire
// view: the original collected history stays intact for subsequent targeted reads.
export function boundedResearchHistory(body,serialize,maxBytes=18000){
 const copy=structuredClone(body), seen=new Map();
 for(let i=copy.messages.length-1;i>=0;i--){
  const message=copy.messages[i];if(message.role!=='tool')continue;
  let data;try{data=JSON.parse(message.content);}catch{continue;}
  const pages=Array.isArray(data.pages)?data.pages:typeof data.text==='string'?[data]:[];
  for(const page of pages){
   const url=canonicalWebURL(page.url);if(!url||typeof page.text!=='string')continue;
   const key=JSON.stringify([url,page.text_offset||0,page.find||page.anchor||'']);
   const later=seen.get(key);
   if(later?.startsWith(page.text)){
    delete page.text;delete page.links;
    page.excerpt_note='Duplicate excerpt: use the later tool response for this exact URL and section.';
   }else seen.set(key,page.text);
  }
  message.content=JSON.stringify(data);
 }
 if(bytes(serialize(copy))<=maxBytes)return copy;
 let perTool=6000;
 while(perTool>=160){
  const candidate=structuredClone(copy);
  for(const message of candidate.messages)if(message.role==='tool'){
   try{message.content=JSON.stringify(compactWebOutput(JSON.parse(message.content),perTool));}catch{ /* malformed output remains visible to validation */ }
  }
  if(bytes(serialize(candidate))<=maxBytes)return candidate;
  perTool=Math.floor(perTool*.7);
 }
 // Remove stale model prose and repair reminders, never source text by paraphrase.
 const lean=structuredClone(copy);
 let reminders=0;
 for(let i=lean.messages.length-1;i>=0;i--){
  const m=lean.messages[i];
  if(m.role==='system'&&i>0&&reminders++>=1){lean.messages.splice(i,1);continue;}
  if(m.role==='assistant'&&!m.tool_calls?.length){lean.messages.splice(i,1);continue;}
  if(m.role==='assistant'&&m.tool_calls?.length){m.content='';if(m.nativeParts)m.nativeParts=m.nativeParts.filter(p=>p.functionCall);}
 }
 for(const m of lean.messages)if(m.role==='tool'){
  try{m.content=JSON.stringify(compactWebOutput(JSON.parse(m.content),400));}catch{}
 }
 if(bytes(serialize(lean))<=maxBytes)return lean;
 // Retain recent exact excerpts; older pages remain retrievable by their URLs.
 // Keep every assistant-call/tool-response pair, but never present an omitted
 // excerpt as evidence the model has seen in this request.
 const toolMessages=lean.messages.filter(m=>m.role==='tool');
 for(const m of toolMessages.slice(0,-2)){
  try{const data=JSON.parse(m.content);m.content=JSON.stringify({url:data.url,omitted:true,note:'Earlier excerpt omitted from this request. Read this URL again with find before citing it.'});}catch{}
  if(bytes(serialize(lean))<=maxBytes)return lean;
 }
 if(bytes(serialize(lean))<=maxBytes)return lean;
 throw Object.assign(Error('research_context_limit'),{status:413});
}
