export function rememberRepairPurpose(result,request) {
 const message=result?.choices?.[0]?.message;
 const last=request?.messages?.at(-1);
 const context=last?.content;
 if(last?.role!=='system'||!message?.tool_calls?.length||typeof context!=='string'||context.length>12000)return result;
 return {...result,choices:result.choices.map((choice,i)=>i?choice:{...choice,message:{...message,tool_calls:message.tool_calls.map(call=>({...call,bridge_repair_context:context}))}})};
}
