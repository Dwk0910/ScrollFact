import type {ReplyContext} from './context.ts'
import type {Result,ClearResult} from './suggest.ts'
export type Finding={id:string;issue:string;draftQuote:string;reason:string;evidenceKind:'source'|'logic'|'user_request';sourceId:string;quote:string}
export type Patch=Finding&{operation:'insert'|'replace'|'delete';placement?:'before'|'after'|'';replacement:string;start:number;end:number}
const issues=new Set(['발언 오해','범위 확대','조건 누락','의도 추측','사실과 의견 혼동','확실성 과장','서로 다른 쟁점','근거 없는 일반화','근거 없는 인과관계','논리적 비약','표현 다듬기'])
const logic=new Set(['근거 없는 인과관계','논리적 비약','근거 없는 일반화','의도 추측'])
/** Independently reassemble server patches. Never trust a generated final text. */
export function checkedPatches(raw:Record<string,unknown>,draft:string,context:ReplyContext,explicit:boolean,source:ClearResult['source']):Result|ClearResult{
 const fail=()=>{throw new Error('답글 수정 구간을 확인하지 못했어요. 원문은 그대로 유지했어요.')}
 const string=(v:unknown,max:number)=>typeof v==='string'&&!!v.trim()&&v.length<=max
 if(raw.schemaVersion!==2||typeof raw.needed!=='boolean'||!string(raw.reason,240)||!Array.isArray(raw.edits)||!Array.isArray(raw.findings)||raw.edits.length>8||raw.findings.length>16) return fail()
 const ids=new Set<string>()
 function item(v:unknown):Finding{
  if(!v||typeof v!=='object')return fail()
  const f=v as Finding
  if(!string(f.id,80)||ids.has(f.id)||!issues.has(f.issue)||!string(f.reason,240)||!string(f.draftQuote,4000)||!draft.includes(f.draftQuote))return fail()
  ids.add(f.id)
  if(f.issue==='표현 다듬기'&&!explicit)return fail()
  if(f.evidenceKind==='source'){
   const s=context.sources.find(s=>s.id===f.sourceId)
   if(!s||!string(f.quote,400)||!s.text.includes(f.quote))return fail()
  }else if(f.sourceId!==''||f.quote!==''||(f.evidenceKind==='logic'?!logic.has(f.issue):f.evidenceKind!=='user_request'||!explicit||f.issue!=='표현 다듬기'))return fail()
  return f
 }
 const edits=raw.edits.map(v=>{
  item(v);const e=v as Patch
  const anchor=draft.indexOf(e.draftQuote),insert=e.operation==='insert'
  if(insert?!['before','after'].includes(String(e.placement)):!!e.placement)return fail()
  const start=anchor+(insert&&e.placement==='after'?e.draftQuote.length:0)
  if(anchor!==draft.lastIndexOf(e.draftQuote)||!Number.isInteger(e.start)||e.start!==start||e.end!==(insert?start:start+e.draftQuote.length)||typeof e.replacement!=='string'||e.replacement.length>4000)return fail()
  if(e.operation==='delete'?e.replacement!=='':!['replace','insert'].includes(e.operation)||!e.replacement.trim())return fail()
  if(!insert&&e.draftQuote===e.replacement)return fail()
  return e
 }).sort((a,b)=>a.start-b.start)
 const findings=raw.findings.map(item)
 for(let i=1;i<edits.length;i++)if(edits[i].start<edits[i-1].end||edits[i].start===edits[i-1].start)return fail()
 if(raw.needed!==(edits.length>0))return fail()
 if(!edits.length){
  const status=raw.status
  if(!['no_issue','no_useful_edit','request_already_satisfied','review_incomplete'].includes(String(status))||status==='no_useful_edit'&&!findings.length||status==='request_already_satisfied'&&!explicit||['no_issue','request_already_satisfied'].includes(String(status))&&findings.length)return fail()
  return {clear:true,reviewOnly:status==='no_useful_edit'||status==='review_incomplete',...(status==='review_incomplete'?{retryable:true}:{}),reason:raw.reason as string,source,findings}
 }
 if(raw.status!=='suggestions_available'||raw.applicationMode!=='atomic')return fail()
 let text=draft
 for(const e of [...edits].reverse())text=text.slice(0,e.start)+e.replacement+text.slice(e.end)
 if(text===draft||text.length>4000||!/[\p{L}\p{N}]/u.test(text)||text!==raw.text)return fail()
 const first=edits[0]
 return {source,text,reason:raw.reason as string,issue:edits.length===1?first.issue:`수정 제안 ${edits.length}곳`,draftQuote:first.draftQuote,quote:first.quote,evidence:context.sources.find(s=>s.id===first.sourceId),edits,findings}
}
