// Capability selection, not prompt summarization. Keep every instruction and
// every source byte. Only omit unrelated tool declarations for a factual
// primary-source question with no local-work request or non-web tool history.
export function selectFactualWebTools(body){
 const raw=body.messages.findLast(m=>m.role==='user')?.content;
 const text=typeof raw==='string'?raw:(raw||[]).map(p=>p.text||'').join('\n');
 if(!/공식\s*(문서|발표|사이트|원문|자료)|official\s+(documentation|docs|source|announcement|website)/i.test(text))return body;
 const intentText=text.replace(/\b[a-zA-Z_$][\w$]*(?:\.[a-zA-Z_$][\w$]*)+\b/g,'API_IDENTIFIER');
 if(/구현|수정|고쳐|작성|만들|설치|다운로드|저장|삭제|배포|실행|\b(?:implement|modify|edit|create|write|install|download|delete|deploy|execute|run)\b/i.test(intentText))return body;
 const web=name=>/(?:^|_)(?:web_search|read_page|browser_open|browser_follow|browser_view)$/.test(name||'');
 const current=body.messages.findLastIndex(m=>m.role==='user');
 if(body.messages.slice(current+1).some(m=>m.tool_calls?.some(c=>!web(c.function?.name))))return body;
 const tools=(body.tools||[]).filter(t=>web(t.function?.name));
 return tools.length?{...body,tools}:body;
}
