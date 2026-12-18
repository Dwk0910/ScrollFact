import {useEffect,useRef,useState} from 'react'
import {researchClaim,type ResearchResult} from '../api/research'
import type {OriginalResult} from '../api/analyze'
export type ResearchState={busy:boolean;message:string;error?:string;result?:ResearchResult}
export const researchKey=(sourceId:string,quote:string)=>JSON.stringify([sourceId,quote])
export function useResearch(server:string,analysisId:string|undefined,scope:string,onResult:(result:ResearchResult)=>void,prepared?:OriginalResult){
 const [states,setStates]=useState<Record<string,ResearchState>>({}),tasks=useRef(new Map<string,AbortController>()),callback=useRef(onResult)
 useEffect(()=>{callback.current=onResult},[onResult])
 const identity=JSON.stringify([server,analysisId,scope]),current=useRef(identity)
 useEffect(()=>{current.current=identity;setStates({});const active=tasks.current;return()=>{current.current='';for(const c of active.values())c.abort();active.clear()}},[identity])
 useEffect(()=>{
  if(prepared?.verificationStatus!=='partial')return
  const seeds:Record<string,ResearchState>={}
  for(const block of prepared.sourceBlocks)for(const check of block.checks){
   if(!check.evidence.length||!['supported','contradicted','contested'].includes(check.status))continue
   const result:ResearchResult={analysisId:prepared.analysisId,sourceId:block.id,quote:check.quote,status:check.status==='contested'?'uncertain':check.status as 'supported'|'contradicted',explanation:check.reason,citations:check.evidence.map(e=>({...e,title:e.title||new URL(e.url).hostname,relation:check.status==='supported'?'supports':check.status==='contradicted'?'contradicts':'context',sourceType:e.sourceType||'secondary_report'})),perspectives:[],readPageCount:new Set(check.evidence.map(e=>e.url)).size,verificationScope:'retrieved_excerpts',completedAt:''}
   seeds[researchKey(block.id,check.quote)]={busy:false,message:'',result}
  }
  setStates(previous=>({...seeds,...previous}))
 },[identity,prepared])
 async function start(sourceId:string,quote:string){if(!analysisId)return;const key=researchKey(sourceId,quote);if(tasks.current.has(key))return;const control=new AbortController();tasks.current.set(key,control);const valid=()=>!control.signal.aborted&&current.current===identity;setStates(s=>({...s,[key]:{busy:true,message:'공개 자료를 찾을 준비를 하고 있어요.'}}));try{const result=await researchClaim(server,analysisId,sourceId,quote,control.signal,message=>{if(valid())setStates(s=>({...s,[key]:{busy:true,message}}))});if(valid()){setStates(s=>({...s,[key]:{busy:false,message:'',result}}));callback.current(result)}}catch(e){if(valid())setStates(s=>({...s,[key]:{busy:false,message:'',error:e instanceof Error?e.message:'리서치를 완료하지 못했어요.'}}))}finally{if(tasks.current.get(key)===control)tasks.current.delete(key)}}
 function cancel(sourceId:string,quote:string){const key=researchKey(sourceId,quote);tasks.current.get(key)?.abort();tasks.current.delete(key);setStates(s=>({...s,[key]:{busy:false,message:'확인을 중단했어요. 미확인 상태를 유지해요.'}}))}
 return {states,start,cancel}
}
