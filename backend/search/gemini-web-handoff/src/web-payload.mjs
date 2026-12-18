// Codex wraps MCP output with timing headers and/or input_text content items.
export function webPayload(value,depth=0){
 if(depth>10||value==null)return null;
 if(typeof value==='string'){
  const text=value.replace(/^Wall time: [^\n]*\r?\nOutput:\s*/,'').trim();
  try{return webPayload(JSON.parse(text),depth+1);}catch{return null;}
 }
 if(Array.isArray(value)){
  for(const item of value){const found=webPayload(item,depth+1);if(found)return found;}return null;
 }
 if(typeof value!=='object')return null;
 if(value.error||Array.isArray(value.pages)||Array.isArray(value.sources)||(typeof value.url==='string'&&typeof value.text==='string'))return value;
 for(const next of [value.result,value.content,value.text]){const found=webPayload(next,depth+1);if(found)return found;}
 return null;
}
