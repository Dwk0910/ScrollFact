import type {ReaderResult} from '../api/analyze'
const colors=['#5975d9','#ad8745','#5b9a9a','#956bb9','#c56874','#598899']
const deferredLabel=/^(?:판단\s*(?:보류|유보)|입장\s*(?:불명확|불분명)|짧은 반응으로 입장을 확정하기 어려움)(?:$|[·:/])/
const isDeferred=(g:ReaderResult['perspectives'][number])=>deferredLabel.test((g.overview||'').trim())||deferredLabel.test(g.label.trim())
export function opinionOverview(groups:ReaderResult['perspectives']){
 const targets=[...new Set(groups.filter(g=>g.overview&&!isDeferred(g)&&g.stance!=='off_topic').map(g=>g.target).filter(Boolean))]
 const buckets:Record<string,ReaderResult['perspectives']>={unclassified:[],off_topic:[],undetermined:[]}
 const info:Record<string,{label:string;color:string}>={unclassified:{label:'세부 관점',color:'#98a2b3'},off_topic:{label:'주제와 무관',color:'#98a2b3'},undetermined:{label:'판단 보류',color:'#98a2b3'}}
 const labels:string[]=[]
 for(const group of groups){
  let key='unclassified'
  if(group.stance==='off_topic'||/^(?:비관련|주제(?:와)?\s*무관|관련\s*없는)(?:$|[·/\s])/.test((group.overview||'').trim())||(!group.overview&&/^(?:주제(?:와)?\s*무관(?:$|한(?:\s|$))|무관한(?:\s|$))/.test(group.label.trim())))key='off_topic'
  else if(isDeferred(group))key='undetermined'
  else if(targets.length===1&&group.target===targets[0]&&group.overview){
   if(!labels.includes(group.overview))labels.push(group.overview)
   key=`category-${group.overview}`
   buckets[key]??=[];info[key]={label:group.overview,color:colors[labels.indexOf(group.overview)%colors.length]}
  }
  buckets[key].push(group)
 }
 for(const list of Object.values(buckets))list.sort((a,b)=>b.entries.length-a.entries.length)
 const counts=Object.fromEntries(Object.entries(buckets).map(([key,list])=>[key,list.reduce((n,g)=>n+g.entries.length,0)]))
 const order=Object.keys(buckets).filter(k=>k.startsWith('category-')).sort((a,b)=>counts[b]-counts[a])
 return {target:targets.length===1?targets[0]:undefined,buckets,counts,info,order,classified:order.reduce((n,key)=>n+counts[key],0)}
}
