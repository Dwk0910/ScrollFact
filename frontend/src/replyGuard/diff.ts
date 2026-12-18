/** Exact token diff. Offsets refer to the original UTF-16 draft, never the AI's coordinates. */
export type DraftEdit={start:number;end:number;before:string;after:string}
export function draftEdits(before:string,after:string):DraftEdit[]{
  if(before===after)return []
  const a=before.match(/\s+|[^\s]+/gu)||[],b=after.match(/\s+|[^\s]+/gu)||[]
  let head=0,tail=0
  while(head<a.length&&head<b.length&&a[head]===b[head])head++
  while(tail<a.length-head&&tail<b.length-head&&a[a.length-1-tail]===b[b.length-1-tail])tail++
  const x=a.slice(head,a.length-tail),y=b.slice(head,b.length-tail)
  // Drafts are bounded to 4,000 characters. Rows use 16-bit lengths (at most 4,000 tokens).
  const rows=Array.from({length:x.length+1},()=>new Uint16Array(y.length+1))
  for(let i=x.length-1;i>=0;i--)for(let j=y.length-1;j>=0;j--)
    rows[i][j]=x[i]===y[j]?rows[i+1][j+1]+1:Math.max(rows[i+1][j],rows[i][j+1])
  const edits:DraftEdit[]=[]
  let i=0,j=0,offset=a.slice(0,head).join('').length,change:DraftEdit|undefined
  const flush=()=>{if(change){edits.push(change);change=undefined}}
  while(i<x.length||j<y.length){
    if(i<x.length&&j<y.length&&x[i]===y[j]){flush();offset+=x[i++].length;j++;continue}
    change??={start:offset,end:offset,before:'',after:''}
    if(i<x.length&&(j===y.length||rows[i+1][j]>=rows[i][j+1])){
      change.before+=x[i];offset+=x[i++].length;change.end=offset
    }else change.after+=y[j++]
  }
  flush()
  // Adjacent replacements separated only by whitespace are one readable phrase edit.
  const merged:DraftEdit[]=[]
  for(const edit of edits){
    const last=merged.at(-1),gap=last?before.slice(last.end,edit.start):''
    if(last&&!gap.trim()){last.before+=gap+edit.before;last.after+=gap+edit.after;last.end=edit.end}
    else merged.push({...edit})
  }
  return merged
}
