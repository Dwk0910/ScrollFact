import type {OriginalResult} from '../api/analyze'
export function needsContinuation(r:OriginalResult){
 return r.readingMode==='selective'&&(!r.overview?.trim()||r.contextGuard?.status==='partial'||r.opinionStatus==='partial'||r.opinionStatus==='not_analyzed'||r.perspectives.some(g=>!g.overview&&g.stance!=='off_topic'))
}
export function recoveryDelay(previous:OriginalResult,next:OriginalResult,stalled:number){
 const reviewed=(r:OriginalResult)=>(r.contextGuard?.coverage?.reviewedSourceIds.length||0)+r.perspectives.reduce((n,g)=>n+g.entries.length+(g.overview?1:0),0)+(r.overview?1:0)
 return reviewed(next)>reviewed(previous)?0:Math.min(30000,2000*2**Math.min(stalled,4))
}
export function waitForContinuation(ms:number,signal:AbortSignal){return new Promise<void>((resolve,reject)=>{
 if(signal.aborted){reject(signal.reason);return}
 const stop=()=>{clearTimeout(timer);reject(signal.reason)}
 const timer=setTimeout(()=>{signal.removeEventListener('abort',stop);resolve()},ms)
 signal.addEventListener('abort',stop,{once:true})
})}
