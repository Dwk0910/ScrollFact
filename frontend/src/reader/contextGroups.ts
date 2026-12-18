import type { ContextCard } from '../api/analyze'

// Semantic links may cross the whole article; highlight groups must remain local.
// Both the panel and page use these disjoint, contiguous windows (at most 4 paragraphs).
export function contextGroups(cards:ContextCard[],passages:{id:string}[]) {
 const order=new Map(passages.map((p,i)=>[p.id,i]))
 const groups:{sourceIds:string[];cards:ContextCard[]}[]=[]
 for(const card of cards){
  const ids=new Set([card.anchor,...card.related].map(q=>q.sourceId).filter(id=>order.has(id)))
  const linked=groups.filter(g=>g.sourceIds.some(id=>ids.has(id)))
  const members=new Set([card,...linked.flatMap(g=>g.cards)])
  for(const group of linked)for(const id of group.sourceIds)ids.add(id)
  for(const group of linked)groups.splice(groups.indexOf(group),1)
  groups.push({sourceIds:[...ids].sort((a,b)=>order.get(a)!-order.get(b)!),cards:cards.filter(c=>members.has(c))})
 }
 const local:typeof groups=[]
 for(const group of groups){
  let run:string[]=[]
  const flush=()=>{if(run.length)local.push({sourceIds:run,cards:group.cards.filter(c=>[c.anchor,...c.related].some(q=>run.includes(q.sourceId)))});run=[]}
  for(const id of group.sourceIds){
   if(run.length&&(order.get(id)!-order.get(run.at(-1)!)! !==1||run.length>=4))flush()
   run.push(id)
  }
  flush()
 }
 return local.sort((a,b)=>(order.get(a.sourceIds[0])??-1)-(order.get(b.sourceIds[0])??-1))
}
