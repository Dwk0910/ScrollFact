import {createInterface} from 'node:readline';
import {compactWebOutput} from './web-output.mjs';
import {WEB_TOOLS} from './web-tools.mjs';
const endpoint=process.env.CODEX_WEB_ENDPOINT,token=process.env.CODEX_GEMINI_TOKEN;
const reply=(id,result)=>process.stdout.write(JSON.stringify({jsonrpc:'2.0',id,result})+'\n');
const input=createInterface({input:process.stdin,crlfDelay:Infinity});
input.on('line',async line=>{
 let m;try{if(line.length>16000)throw Error('Request too large');m=JSON.parse(line);if(m.id===undefined)return;
  if(m.method==='initialize'){reply(m.id,{protocolVersion:m.params?.protocolVersion||'2024-11-05',capabilities:{tools:{}},serverInfo:{name:'gemini-web',version:'0.3.23'}});return;}
  if(m.method==='ping'){reply(m.id,{});return;}
  if(m.method==='tools/list'){reply(m.id,{tools:WEB_TOOLS});return;}
  if(m.method!=='tools/call')throw Error('Unsupported MCP method');
  const u=new URL(endpoint);if(u.hostname!=='127.0.0.1'||u.protocol!=='http:'||u.pathname!=='/tools'||!token)throw Error('Web service configuration unavailable');
  const response=await fetch(endpoint,{method:'POST',headers:{'Content-Type':'application/json',Authorization:'Bearer '+token},body:JSON.stringify(m.params),signal:AbortSignal.timeout(110000)});
  if(!response.ok)throw Error('Local web service HTTP '+response.status);
  const data=await response.json();reply(m.id,{isError:!!data.error,content:[{type:'text',text:JSON.stringify(data.error?{error:data.error}:compactWebOutput(data.result))}]});
 }catch(e){if(m?.id!==undefined)reply(m.id,{isError:true,content:[{type:'text',text:JSON.stringify({error:e.message})}]});}
});
