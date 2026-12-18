import samples from '../../../scripts/demo-api/reply-guard.json' with {type:'json'}
import {isPreparedArticle} from '../shared/preparedArticle.ts'
import type {ContextReader, ReplyContext} from './context.ts'
import type {Patch} from './patches.ts'
import type {reviewDraft} from './suggest.ts'

// Use the same three edits as the article server, even if the passage selector
// did not send its comparison quote for a short draft.
const sample = samples.cases.find(item => item.matchEditPhrase)!
const variants = [sample, sample.styles!['1'], sample.styles!['2']]
const source = {id:'prepared-hotel-comparison', kind:'본문' as const, text:sample.quote}
const prepared: ReplyContext = {origin:'ScrollFact', sources:[source]}
const phrase = new RegExp(sample.edit!.draftQuote.split(' ').join('[\\s\\u200B-\\u200D\\uFEFF]*'), 'u')

function pause(ms:number, signal:AbortSignal) {
  signal.throwIfAborted()
  return new Promise<void>((resolve,reject)=>{
    const cancel=()=>{clearTimeout(timer); reject(signal.reason)}
    const timer=setTimeout(()=>{
      signal.removeEventListener('abort',cancel)
      resolve()
    },ms)
    signal.addEventListener('abort',cancel,{once:true})
  })
}

export function articleReplyGuard(url:()=>string, read:ContextReader, remote:typeof reviewDraft) {
  const matches = (draft:string) => phrase.test(draft) && isPreparedArticle(url())
  const readContext:ContextReader = (field,draft) => matches(draft) ? prepared : read(field,draft)
  const review:typeof reviewDraft = async (...args) => {
    const [draft,,signal,style=0] = args
    signal.throwIfAborted()
    if (!matches(draft)) return remote(...args)
    const {edit,reason} = variants[style] ?? sample
    // Match the first-review timing in scripts/demo-api/server.py. Keep tab changes instant.
    const progress = args[6]
    if (style===0 && progress) {
      await pause(1800,signal)
      const chunks = Math.ceil(reason.length/4)
      for (let i=1;i<=chunks;i++) {
        signal.throwIfAborted()
        progress({stage:'draft',text:reason.slice(0,i*4)})
        await pause(2200/chunks,signal)
      }
      signal.throwIfAborted()
    }
    const replacement = edit!.replacement
    const cited = edit!.evidenceKind === 'source'
    const edits:Patch[] = []
    const text = draft.replace(new RegExp(phrase,'gu'), (draftQuote,start) => {
      edits.push({
        id:'demo-edit-'+(edits.length+1), operation:'replace', draftQuote, start,
        end:start+draftQuote.length, replacement, issue:sample.issue!, reason,
        evidenceKind:cited?'source':'logic', sourceId:cited?source.id:'', quote:cited?source.text:'',
      })
      return replacement
    })
    return {source:'ScrollFact', prepared:true, text, edits, reason, issue:sample.issue!,
      draftQuote:edits[0].draftQuote, quote:edits[0].quote, evidence:cited?source:undefined}
  }
  return {readContext, review}
}
