import {randomBytes} from 'node:crypto';
import {createInterface} from 'node:readline';
import {createWebService} from './gemini-web-handoff/src/web-tools.mjs';
import {research} from './research.mjs';
const lines=createInterface({input:process.stdin})[Symbol.asyncIterator]();
const send=value=>process.stdout.write(JSON.stringify(value)+'\n');
const read=async()=>{const line=await lines.next();if(line.done)throw Error('research_host_disconnected');return JSON.parse(line.value);};
const input=await read(),deadline=Date.now()+Math.min(input.timeoutMs||180000,180000);
let web;
process.once('SIGTERM',()=>{void web?.close().finally(()=>process.exit(0));});
try{
 web=await createWebService({apiKey:'NO_KEY_IN_SEARCH_PROCESS',token:randomBytes(32).toString('hex'),prefetch:true,searchMode:'headless',budget:{remainingMs:()=>deadline-Date.now(),reserve:()=>false}});
 // Only stdio is used by the host. The supplied service's authenticated local
 // listener is not exposed to clients; no API key is sent to this process.
 const result=await research(input,{web,remainingMs:()=>deadline-Date.now(),progress:data=>send({type:'progress',...data}),invoke:async payload=>{send({type:'model',payload});const reply=await read();if(reply.error)throw Object.assign(Error(typeof reply.error==='string'?reply.error:reply.error.code),{status:reply.error?.status});return reply.envelope;}});
 send({type:'result',result});
}catch(error){send({type:'error',code:String(error.message).slice(0,300)});process.exitCode=1;}
finally{await web?.close();process.stdin.destroy();}
