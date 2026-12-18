export type ReplyStreamEvent={event:string;data:unknown}
/** Decode real HTTP chunks. Partial UTF-8 and SSE frames stay buffered. */
export async function readReplyStream(response:Response,signal:AbortSignal,receive:(event:ReplyStreamEvent)=>void):Promise<unknown>{
 if(!response.body)throw new Error('답글 응답 연결을 열지 못했어요.')
 const reader=response.body.getReader(),decoder=new TextDecoder()
 let pending='',event='message',data:string[]=[],answer:unknown,finished=false
 const line=(text:string)=>{
  if(!text){if(data.length){const value:unknown=JSON.parse(data.join('\n'));receive({event,data:value});if(event==='result'){answer=value;finished=true}if(event==='failure')throw new Error(value&&typeof value==='object'&&'detail' in value?String(value.detail):'답글 검토를 마치지 못했어요.')}event='message';data=[];return}
  if(text.startsWith('event:'))event=text.slice(6).trim()
  if(text.startsWith('data:'))data.push(text.slice(5).replace(/^ /,''))
 }
 try{
  while(!finished){signal.throwIfAborted();const part=await reader.read();pending+=decoder.decode(part.value,{stream:!part.done});let i:number
   while((i=pending.indexOf('\n'))>=0){line(pending.slice(0,i).replace(/\r$/,''));pending=pending.slice(i+1)}
   if(part.done){if(pending)line(pending);line('');break}
  }
  if(!finished)throw new Error('답글 검토 연결이 중간에 끊겼어요.')
  return answer
 }finally{await reader.cancel().catch(()=>undefined);reader.releaseLock()}
}
