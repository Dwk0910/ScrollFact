import {mkdirSync,readFileSync,writeFileSync} from 'node:fs'
import {stripTypeScriptTypes} from 'node:module'
const file=name=>new URL('../src/replyGuard/'+name,import.meta.url)
const read=name=>readFileSync(file(name),'utf8')
const code=stripTypeScriptTypes(read('motion.ts')+'\n'+read('context.ts')+'\n'+read('suggest.ts').replace(/^import .*$/gm,'')+'\n'+read('widget.ts').replace(/^import .*$/gm,''))
const html=read('demo.html')
  .replace('__LOGO__','data:image/png;base64,'+readFileSync(file('logo.png')).toString('base64'))
  .replace('__WIDGET__',()=>code)
  .replace('__CSS__',()=>JSON.stringify(read('widget.css')))
const output=new URL('../../docs/prototypes/',import.meta.url)
mkdirSync(output,{recursive:true})
writeFileSync(new URL('reply-guard-live.html',output),html)
