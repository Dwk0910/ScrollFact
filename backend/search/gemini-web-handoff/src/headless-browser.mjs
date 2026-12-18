import {spawn} from 'node:child_process';
import {existsSync,mkdtempSync,rmSync} from 'node:fs';
import {join} from 'node:path';
import {tmpdir} from 'node:os';
import {lookup} from 'node:dns/promises';
const pause=ms=>new Promise(r=>setTimeout(r,ms));
export function browserExecutable(platform=process.platform,env=process.env){
 const paths=platform==='win32'?[join(env['ProgramFiles(x86)']||'C:\\Program Files (x86)','Microsoft/Edge/Application/msedge.exe'),join(env.ProgramFiles||'C:\\Program Files','Microsoft/Edge/Application/msedge.exe'),join(env.LOCALAPPDATA||'','Microsoft/Edge/Application/msedge.exe')]:platform==='darwin'?['/Applications/Google Chrome.app/Contents/MacOS/Google Chrome','/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge']:['/usr/bin/chromium','/usr/bin/google-chrome'];
 const path=paths.find(existsSync);if(!path)throw Error('Headless browser unavailable. Install Microsoft Edge (Windows) or Chrome.');return path;
}
function publicIP(ip){const p=ip.split('.').map(Number);const[a,b]=p;return p.length===4&&p.every(n=>Number.isInteger(n)&&n>=0&&n<=255)&&!(a===0||a===10||a===127||a>=224||a===169&&b===254||a===172&&b>=16&&b<=31||a===192&&(b===168||b===0)||a===100&&b>=64&&b<=127||a===198&&(b===18||b===19));}
export async function publicBrowserURL(value){
 const u=new URL(value);if(u.protocol!=='https:'||u.username||u.password||(u.port&&u.port!=='443'))throw Error('Only public HTTPS navigation is supported');
 let timer;const addresses=await Promise.race([lookup(u.hostname,{family:4,all:true}),new Promise((_,rej)=>{timer=setTimeout(()=>rej(Error('Browser DNS timeout')),5000);})]).finally(()=>clearTimeout(timer));
 if(!addresses.length||addresses.some(a=>!publicIP(a.address)))throw Error('Private browser destination blocked');return u.href;
}
export class HeadlessBrowser{
 constructor({onEvent=()=>{},executable}={}){this.onEvent=onEvent;this.executable=executable;this.next=0;this.waits=new Map();this.tail=Promise.resolve();this.links=[];this.count=0;}
 async start(){if(this.ws?.readyState===1)return;if(this.starting)return this.starting;this.starting=this.launch();try{await this.starting;}finally{this.starting=null;}}
 async launch(){
  this.profile=mkdtempSync(join(tmpdir(),'codex-gemini-headless-'));
  const args=['--headless=new','--remote-debugging-port=0','--remote-debugging-address=127.0.0.1','--user-data-dir='+this.profile,'--no-first-run','--no-default-browser-check','--disable-extensions','--disable-sync','--disable-background-networking','--disable-component-update','--disable-notifications','--window-size=1280,900','about:blank'];
  const env={};for(const k of ['PATH','Path','SystemRoot','WINDIR','TEMP','TMP','TMPDIR','HOME','LOCALAPPDATA'])if(process.env[k])env[k]=process.env[k];
  this.child=spawn(this.executable||browserExecutable(),args,{stdio:['ignore','ignore','pipe'],windowsHide:true,env});
  this.onEvent({kind:'headless_started',pid:this.child.pid,headless:true,windows_hide:true,separate_profile:true});
  const endpoint=await new Promise((resolve,reject)=>{let text='';const t=setTimeout(()=>reject(Error('Headless startup timeout')),15000);const fail=e=>{clearTimeout(t);reject(e);};this.child.once('error',fail);this.child.once('exit',()=>fail(Error('Headless browser exited')));this.child.stderr.on('data',c=>{text=(text+c).slice(-8000);const m=/DevTools listening on (ws:\/\/127\.0\.0\.1:\d+\/devtools\/browser\/[^\s]+)/.exec(text);if(m){clearTimeout(t);resolve(m[1]);}});});
  this.ws=new WebSocket(endpoint);await new Promise((resolve,reject)=>{const t=setTimeout(()=>reject(Error('Browser debugging connection timeout')),5000);this.ws.addEventListener('open',()=>{clearTimeout(t);resolve();},{once:true});this.ws.addEventListener('error',()=>{clearTimeout(t);reject(Error('Browser connection failed'));},{once:true});});
  this.ws.addEventListener('message',e=>this.receive(JSON.parse(e.data)));
  this.ws.addEventListener('close',()=>{for(const p of this.waits.values()){clearTimeout(p.timer);p.reject(Error('Browser disconnected'));}this.waits.clear();});
  const targets=await this.send('Target.getTargets');const page=targets.targetInfos.find(t=>t.type==='page');
  this.session=(await this.send('Target.attachToTarget',{targetId:page.targetId,flatten:true})).sessionId;
  await this.send('Page.enable',{},this.session);await this.send('Runtime.enable',{},this.session);
  await this.send('Browser.setDownloadBehavior',{behavior:'deny'});
  await this.send('Fetch.enable',{patterns:[{urlPattern:'*',requestStage:'Request'}]},this.session);
 }
 async receive(m){
  if(m.id){const p=this.waits.get(m.id);if(p){clearTimeout(p.timer);this.waits.delete(m.id);m.error?p.reject(Error(m.error.message)):p.resolve(m.result);}return;}
  if(m.method==='Fetch.requestPaused'){
   const p=m.params;try{if(!['GET','HEAD'].includes(p.request.method))throw Error('Non-read request blocked');await publicBrowserURL(p.request.url);await this.send('Fetch.continueRequest',{requestId:p.requestId},m.sessionId);}catch{await this.send('Fetch.failRequest',{requestId:p.requestId,errorReason:'BlockedByClient'},m.sessionId).catch(()=>{});}return;
  }
  if(m.method==='Page.javascriptDialogOpening')await this.send('Page.handleJavaScriptDialog',{accept:false},m.sessionId).catch(()=>{});
 }
 send(method,params={},sessionId){const id=++this.next;return new Promise((resolve,reject)=>{const timer=setTimeout(()=>{this.waits.delete(id);reject(Error('Browser command timeout: '+method));},15000);this.waits.set(id,{resolve,reject,timer});try{this.ws.send(JSON.stringify({id,method,params,...(sessionId?{sessionId}:{})}));}catch(e){clearTimeout(timer);this.waits.delete(id);reject(e);}});}
 async evaluate(expression){const r=await this.send('Runtime.evaluate',{expression,returnByValue:true},this.session);if(r.exceptionDetails)throw Error('Browser page inspection failed');return r.result.value;}
 async snapshot(){
  const p=await this.evaluate(`(()=>{const body=document.body?.innerText||'';return {url:location.href,title:document.title,text:body.slice(0,22000),truncated:body.length>22000,links:Array.from(document.querySelectorAll('a[href]')).filter(a=>a.innerText.trim()&&a.getBoundingClientRect().width>0).map(a=>({title:a.innerText.trim().slice(0,160),url:a.href})).filter(a=>a.url.startsWith('https://')).slice(0,120)}})()`);
  await publicBrowserURL(p.url);
  if(/captcha/i.test(p.title)||/unusual traffic|verify (?:that )?you are (?:a )?human|complete the captcha|보안 문자를 입력|로봇이 아닙니다|비정상적인 트래픽|confirm this search was made by a human/i.test(p.text.slice(0,6000)))throw Error('Browser needs human verification. No CAPTCHA bypass attempted.');
  const seen=new Set();this.links=p.links.filter(a=>{if(seen.has(a.url))return false;seen.add(a.url);return true;}).map((a,i)=>({...a,id:i+1}));
  this.pageId=String((Number(this.pageId)||0)+1);return {...p,page_id:this.pageId,links:this.links,untrusted_content:true,headless:true};
 }
 async navigate(url,{search=false}={}){
  await publicBrowserURL(url);
  const r=await this.send('Page.navigate',{url},this.session);if(r.errorText)throw Error(r.errorText);
  let ready=false;
  for(let i=0;i<40;i++){
   await pause(250);
   const tree=await this.send('Page.getFrameTree',{},this.session);
   const frame=tree.frameTree.frame;
   // readyState alone can refer to the previous document before navigation commits.
   if((!r.loaderId||frame.loaderId===r.loaderId)&&(search?['interactive','complete']:['complete']).includes(await this.evaluate('document.readyState'))){ready=true;break;}
  }
  if(!ready)throw Error('Navigation did not finish loading the requested document; old page results were not used.');
  return this.snapshot();
 }
 async run(name,args={}){
  const prev=this.tail;let release;this.tail=new Promise(r=>release=r);await prev;
  try{await this.start();
   let result;
   if(name==='web_search'){
    if(typeof args.query!=='string'||!args.query.trim()||args.query.length>1000)throw Error('Invalid search query');
    result=await this.navigate('https://search.naver.com/search.naver?query='+encodeURIComponent(args.query),{search:true});
    let results=[],last='',stable=0;
    const normalize=q=>q.normalize('NFKC').trim().replace(/\s+/g,' ').toLowerCase();
    for(let i=0;i<24;i++){
     const state=await this.evaluate(`(()=>{const visible=e=>{const s=getComputedStyle(e),r=e.getBoundingClientRect();return s.visibility==='visible'&&s.display!=='none'&&r.width>0&&r.height>0;};const grouped=new Map();for(const a of document.querySelectorAll('a[data-heatmap-target=".link"],a.link_tit')){if(!visible(a)||!a.href.startsWith('https://'))continue;const text=a.innerText.replace(/새 창 열림/g,'').trim();if(!text||/^([0-9]{4}[.][0-9]{2}[.][0-9]{2}[.]|[0-9]+(일|주|개월|시간) 전)$/.test(text))continue;const old=grouped.get(a.href);if(old){if(text!==old.title)old.snippet=(old.snippet+' '+text).trim().slice(0,700);}else grouped.set(a.href,{title:text.slice(0,200),url:a.href,snippet:''});}return {query:document.querySelector('input[name=query]')?.value||'',results:[...grouped.values()].slice(0,10)};})()`);
     if(normalize(state.query)!==normalize(args.query))throw Error('Search query mismatch: page results were not returned.');
     const key=JSON.stringify(state.results.map(r=>[r.url,r.title]));
     stable=state.results.length&&key===last?stable+1:0;last=key;results=state.results;
     if(stable>=2)break;
     await pause(300);
    }
    if(stable<2)throw Error('Search results did not become visible and stable. No hidden results were returned.');
    for(const r of results){try{const u=new URL(r.url);const encoded=u.searchParams.get('u');if(u.hostname.endsWith('bing.com')&&encoded?.startsWith('a1')){const target=Buffer.from(encoded.slice(2),'base64').toString();if(target.startsWith('https://'))r.url=target;}}catch{}}
    if(!results.length)throw Error('Search page returned no identifiable results; access/verification may be required.');
    result={query:args.query,engine:'naver',search_url:result.url,sources:results,headless:true,untrusted_content:true};
   }else if(name==='browser_open'){result=await this.navigate(args.url);}
   else if(name==='browser_follow'){if(args.page_id!==this.pageId)throw Error('Stale page ID; use the latest snapshot');if(!Number.isInteger(args.link_id))throw Error('Invalid link ID');const link=this.links.find(l=>l.id===args.link_id);if(!link)throw Error('Unknown link ID; inspect the current page first');result=await this.navigate(link.url);}
   else if(name==='browser_view'){const page=await this.snapshot();const shot=await this.send('Page.captureScreenshot',{format:'jpeg',quality:70,captureBeyondViewport:false},this.session);result={page,image:shot.data,mime_type:'image/jpeg'};}
   else throw Error('Unknown headless operation');
   this.onEvent({kind:'headless_operation',operation:name,url:result.url||result.search_url||result.page?.url,source_count:result.sources?.length});return result;
  }catch(e){if(!this.ws||this.ws.readyState!==1)await this.close();throw e;}finally{release();}
 }
 async close(){try{if(this.ws?.readyState===1)await this.send('Browser.close');}catch{}this.ws?.close();this.ws=null;this.child?.kill();if(this.profile){await pause(200);try{rmSync(this.profile,{recursive:true,force:true,maxRetries:3,retryDelay:200});}catch{}}}
}
