#!/usr/bin/env node
import {prepareSourceIdentity,enforceSourceIdentity} from './source-identity.mjs';
import {scopedToolCache} from './scoped-tool-cache.mjs';
import {withRequestDeadline} from './research-caller/request-deadline.mjs';
import {withToolSchemaRepair} from './research-caller/repair-invalid-tool-call.mjs';
import {createNativeWorkflow} from './native-workflow.mjs';
import {reconcileToolContext} from './tool-context.mjs';
import {rememberRepairPurpose} from './repair-context.mjs';
import {verifiedNarrative} from './verified-narrative.mjs';
import {prepareArtifactEvidence} from './artifact-evidence.mjs';
import {preparePresentationRequest} from './presentation-request.mjs';
import {addReadPageSources} from './web-sources.mjs';
import {prepareWebProgress,prepareWebEvidence} from './web-progress.mjs';
import {createWebService,WEB_INSTRUCTIONS} from './web-tools.mjs';
import {privatePythonEnvironment,PRIVATE_PYTHON_INSTRUCTIONS} from './private-python.mjs';
import {prepareRunningCommand} from './running-command.mjs';
import {createArtifactLinks} from './artifact-links.mjs';
import {installBundledSkill,verifyBundledSkill} from './bundled-skills.mjs';
import {createPersistentRateGates} from './persistent-rate-gate.mjs';
import {createLiveCaller} from './live-codex.mjs';
import {prepareApprovalRecovery,preparePrematurePermissionRecovery} from './approval-recovery.mjs';
// Modified distribution entrypoint. The pinned upstream Rust binary is unmodified.
import { spawn } from 'node:child_process';
import { mkdirSync,readFileSync,writeFileSync,openSync,closeSync,unlinkSync,existsSync } from 'node:fs';
import { dirname,join,resolve,delimiter } from 'node:path';
import { fileURLToPath } from 'node:url';
import { randomBytes,createHash } from 'node:crypto';
import { createBridge,makeCache } from '../runtime/bridge.mjs';
import { executeCall } from '../runtime/caller.mjs';
import { createRecorder } from '../runtime/logging.mjs';
import { buildTaskConfig,isolatedEnvironment,WINDOWS_COMMAND_INSTRUCTIONS } from '../runtime/codex-task.mjs';
import {launcherArguments,listModels,pickModel,readSelection,saveSelection,readNativeMenuSelection,modelStateDirectory,probeModel} from './models.mjs';
import { writeGeminiModelCatalog,reasoningLevels } from '../runtime/model-profile.mjs';

const root=resolve(dirname(fileURLToPath(import.meta.url)),'..');
const SHA=/^[a-f0-9]{64}$/;
export function validateRelease(value) {
  const p=value?.policy;
  if(value?.schema_version!==1||!['validated','release_candidate'].includes(value.status)||value.codex_version!=='0.172.0'
    ||!/^gemini-[A-Za-z0-9._-]{1,180}$/.test(value.model||'')||!Number.isInteger(value.spacing_ms)||value.spacing_ms<5000||value.spacing_ms>60000
    ||!p||p.modelFallback!==false||!['explicit_503','legacy'].includes(p.retryMode)||p.transport!=='native'||!Number.isInteger(p.maxAttempts)||p.maxAttempts<1||p.maxAttempts>6
    ||!Number.isFinite(p.attemptTimeoutMs)||p.attemptTimeoutMs<1000||p.attemptTimeoutMs>180000
    ||!Number.isFinite(p.turnBudgetMs)||p.turnBudgetMs<p.attemptTimeoutMs||p.turnBudgetMs>240000
    ||!Number.isFinite(p.backoffMs)||p.backoffMs<0||p.backoffMs>10000||!/^[A-Za-z0-9_.:-]{1,100}$/.test(p.id||''))throw Error('Invalid installed release policy. Reinstall from the complete distribution.');
  if(value.status==='validated'){
    const v=value.validation,recent=v?.latest_10;
    if(value.finalized!==true||!['call_limit','time_limit','observed_target'].includes(value.stop_reason)
      ||v?.real_api!==true||v.coding_tasks!==true||v.observed_only!==true||!Number.isInteger(v.attempted)||v.attempted<20
      ||!Number.isInteger(v.passed)||v.passed<0||v.passed>v.attempted||v.passed/v.attempted<0.9
      ||!Number.isFinite(v.success_rate)||Math.abs(v.success_rate-v.passed/v.attempted)>1e-10
      ||!Number.isInteger(v.completed_tasks)||v.completed_tasks<20||v.completed_tasks>v.attempted||v.minimum_tasks!==20
      ||!recent||recent.count!==10||!Number.isInteger(recent.successes)||recent.successes<9||recent.successes>10
      ||recent.failures!==10-recent.successes||!Number.isFinite(recent.success_rate)||Math.abs(recent.success_rate-recent.successes/10)>1e-10
      ||typeof v.campaign_id!=='string'||!v.campaign_id)throw Error('The release validation receipt is incomplete.');
  }
  return value;
}
export function parseArguments(args) {
  const forward=[];let maxCalls=120,minutes=30,literal=false;
  const forbidden=/^(?:-m|-c|-p|--model|--config|--profile|--remote|--remote-auth-token-env|--oss|--oss-provider|--enable|--disable)(?:=|$)/;
  const blockedCommands=new Set(['app-server','update','login','logout','remote-control']);
  for(let i=0;i<args.length;i++){
    const arg=args[i];
    if(arg==='--'){literal=true;forward.push(arg);continue;}
    if(!literal&&['--max-calls','--session-minutes'].includes(arg)){
      const raw=args[++i],number=Number(raw),limit=arg==='--max-calls'?10000:1440;
      if(!/^\d+$/.test(raw||'')||!Number.isSafeInteger(number)||number<1||number>limit)throw Error(`Invalid ${arg}. Expected 1-${limit}.`);
      if(arg==='--max-calls')maxCalls=number;else minutes=number;
    } else {
      if(!literal&&(forbidden.test(arg)||/^-c.+|^-m.+|^-p.+/.test(arg)))throw Error('This command uses the installed Gemini model and connection policy. Provider, model, remote-server and config overrides are not accepted.');
      if(!literal&&forward.length===0&&blockedCommands.has(arg))throw Error('Use the distribution installer to manage this dedicated Codex installation.');
      forward.push(arg);
    }
  }
  return {args:['--no-daemon',...forward],maxCalls,durationMs:minutes*60000};
}

export const INTERACTIVE_PERMISSION_INSTRUCTIONS = `The user should never need to mention require_escalated or ask you to request approval. Carry out ordinary task requests through the complete execution and approval workflow. Never infer that access is impossible from an earlier turn or substitute partial environment information for a requested direct query without trying the necessary operation. Use ordinary sandboxed execution first for routine commands. Once the current task has established an explicit permission failure for a resource, do not test several equivalent unprivileged commands against that same resource. If the remaining necessary work consists of related read-only queries requiring the same access, request them together in one scoped command and describe their scope in the justification. When a necessary command fails because of a sandbox permission restriction (for example Access denied, EACCES, EPERM, or an unavailable protected path), inspect the error and determine whether the requested operation actually needs broader access. Do not stop merely because the first sandboxed attempt failed.
If broader access is needed and the execution tool supports it, retry the narrowly scoped command using sandbox_permissions="require_escalated" and a concise justification explaining the operation and why permission is needed. Use the tool's approval request directly instead of asking a redundant chat question first. Keep the command, working directory and task scope clear; do not combine unrelated operations into the elevated request. Do not retry syntax errors, missing executables or incorrect paths as permission errors.
require_escalated requests permission through Codex; it does not grant permission automatically or guarantee Windows administrator privileges. Honor the user's approval decision and any enforced policy. If approval is denied, escalation is forbidden/unavailable, or the approved command still fails, explain the concrete error and required action; do not repeatedly request the same denied operation, switch shells to evade restrictions, disable the sandbox, or change execution/security policy to bypass the denial. Never use a blanket administrator shell or assume every command needs escalation. A successful command or completed side effect must not be repeated just to obtain a clean-looking result.`;

export const PRESENTATION_INSTRUCTIONS = `Write readable, restrained Markdown. During multi-step work, give a brief commentary before a meaningful tool batch and when evidence changes your approach. Describe only observed results or intended next actions, never pretend a pending action completed. Avoid repetitive narration and do not make extra API calls solely for updates. Use concise descriptive link labels; never repeat a raw URL after its Markdown link. Put multiple source links on separate bullet lines, not one long inline list. Keep ordinary prose plain. Use no colored emphasis, ANSI escapes or HTML color tags; ordinary emphasis is bold only. Emphasize only a short, decision-relevant conclusion or an important changed value with **bold**; usually zero to two brief spans per answer, never entire paragraphs or every bullet. Do not manufacture an emphasis quota. Use inline code only for actual commands, paths, identifiers and literal values, and fenced code with a language only when useful. Use headings only for genuinely long or multi-section answers. Avoid decorative emoji, repeated symbols, gratuitous tables, ASCII banners, ANSI escape sequences and HTML color tags. The client theme owns colors. For files you actually created or verified in the current workspace, include a Markdown link [filename](relative/path) in the final answer, not just an inline-code filename. Do not invent paths or links. The launcher turns supported file links into local previews; Windows Terminal uses Ctrl+click. In that preview the user can click to open the file in its default app or show its folder. Links work only while this Codex session is open. Preserve source code and quoted content exactly; never insert styling inside them. User-requested output formats override these presentation defaults.
For requested flowcharts, architecture diagrams, trees and process diagrams, use the installed diagram-design skill to create a self-contained HTML/SVG artifact and provide a clickable Markdown file link in the final answer. Do not replace the artifact with terminal ASCII/Unicode art unless the user explicitly asks for a text-only diagram. Do not launch a separate terminal viewer. Follow its original workflow instead of the earlier abbreviated local diagram rules. Before writing a diagram, explicitly read references/style-guide.md, the selected references/type-*.md, references/output-spec.md and references/primitives-core.md; reading only assets/template.html is not sufficient. Read independent required references together in one tool invocation with enough output budget to avoid truncation. Use the exact reference paths above instead of discovering them again. Do not read a known file in repeated tiny character slices or probe guessed headings with string.find; a missing heading returns -1 and is not a valid section offset. If output is truncated, request only the missing range once. Reuse instructions already read in this conversation, including on follow-up edits; reread only changed or missing content. After acquiring the required references, create the requested artifact before optional environment probes or exploration of unrelated exports. On Windows read UTF-8 skill files with Get-Content -Raw -Encoding UTF8 and write HTML as UTF-8, so template punctuation and Korean remain intact. It produces HTML/SVG artifacts; do not pretend this CLI renders those artifacts inline. Preserve user brand choices, and follow the skill's onboarding gate. On Windows detect available Python (python, py -3, or python3) before running the packaged checks. Never claim checks or PNG/PDF export passed if the required Python/Playwright dependencies are missing. Do not install dependencies or change a project merely to style a normal text answer.`;

export function savedApprovalReviewer(config='') {
  const top=config.split(/^\s*\[/m)[0];
  return /^approvals_reviewer\s*=\s*["']auto_review["']\s*(?:#.*)?$/m.test(top)?'auto_review':'user';
}
export function selectReviewModel(models) {
  const ids=models.map(m=>m.id).filter(id=>!/(live|audio|tts|image|transcribe)/i.test(id));
  return ['gemini-3.5-flash-lite','gemini-3.1-flash-lite'].find(id=>ids.includes(id))||ids[0];
}
export function productionConfig({contextWindow=128000,platform=process.platform,reviewer='user',...options}) {
  let instructions=platform==='win32'?WINDOWS_COMMAND_INSTRUCTIONS.replace('If execution is denied by policy, stop and report the denial without switching shells, changing execution policy, or bypassing the sandbox.',INTERACTIVE_PERMISSION_INSTRUCTIONS):INTERACTIVE_PERMISSION_INSTRUCTIONS;
  instructions+='\n\n'+WEB_INSTRUCTIONS+'\n\n'+PRESENTATION_INSTRUCTIONS+'\n\n'+PRIVATE_PYTHON_INSTRUCTIONS;
  let config=buildTaskConfig({...options,platform});
  if(platform==='win32')config=config.replace('developer_instructions='+JSON.stringify(WINDOWS_COMMAND_INSTRUCTIONS),'developer_instructions='+JSON.stringify(instructions));
  else config='developer_instructions='+JSON.stringify(instructions)+'\n'+config;
  if(!['user','auto_review'].includes(reviewer))throw Error('Invalid approval reviewer');
  return 'approvals_reviewer='+JSON.stringify(reviewer)+'\n'+(platform==='win32'?'suppress_unstable_features_warning=true\n':'')+config
    .replace('stream_max_retries=0','stream_max_retries=1')
    .replace('model_context_window=128000',`model_context_window=${contextWindow}`)
    .replace('model_auto_compact_token_limit=96000',`model_auto_compact_token_limit=${Math.floor(contextWindow*.75)}`);
}

export function optionArguments(args){const end=args.indexOf('--');return end<0?args:args.slice(0,end);}
export function nativeEnvironment({codexHome,token,directory=root,target}){
  const env=privatePythonEnvironment(isolatedEnvironment({codexHome,token}),resolve(directory,'../..','python'));
  env.CODEX_PRIVATE_PYTHON_HOME=resolve(directory,'../..','python');
  delete env.NO_COLOR; // Interactive Codex owns native color and Markdown styling.
  env.COLORTERM ||= 'truecolor';
  for(const name of ['WT_SESSION','TERM_PROGRAM','TERM_PROGRAM_VERSION'])if(process.env[name])env[name]=process.env[name];
  // A confirmed Windows Terminal session takes precedence over stale inherited TERM_PROGRAM.
  if(process.env.WT_SESSION)env.TERM_PROGRAM='WindowsTerminal';
  const pathKey=Object.keys(env).find(k=>k.toUpperCase()==='PATH')||'PATH';
  // Match upstream's platform package path and expose our private Node runtime
  // to the coding tools, without inheriting provider credentials.
  const prepend=[join(directory,'python-bin'),join(directory,'node'),join(directory,'upstream','vendor',target,'codex-path')];
  env[pathKey]=[...prepend,env[pathKey]||''].filter(Boolean).join(delimiter);
  return env;
}
export function createSessionBudget({maxCalls,durationMs,now=()=>performance.now()}) {
  const start=now();let calls=0;
  return {reserve(){if(calls>=maxCalls||now()-start>=durationMs)return false;calls++;return true;},remainingMs:()=>Math.max(0,durationMs-(now()-start)),get calls(){return calls;}};
}
export function sessionLimitError(budget) {
  if(budget.remainingMs()<=0)return Object.assign(Error('Local session time limit reached. No further Gemini requests are sent. Close this validation session and start Codex Gemini again for normal use.'),{status:429,classification:'session_time_limit'});
  return null;
}
export function explainCallError(error,budget){
  if(['deadline_exceeded','client_timeout','call_budget_exhausted'].includes(error?.classification)){
    const expired=sessionLimitError(budget);if(expired)return expired;
  }
  if(error?.classification==='call_budget_exhausted')return Object.assign(Error('Local session API call limit reached (including retries). No further requests are sent. Start a new session only if you want a new call budget.'),{status:429,classification:'session_call_limit'});
  return error;
}
export function verifyRuntime(directory,hashes) {
  for(const name of ['error-card.mjs','native-gemini.mjs','bridge.mjs','caller.mjs','rate-gate.mjs','local-execution.mjs','codex-task.mjs','logging.mjs','model-profile.mjs']){
    if(!SHA.test(hashes?.[name]||'')||createHash('sha256').update(readFileSync(join(directory,name))).digest('hex')!==hashes[name])throw Error(`Installed transport verification failed: ${name}.`);
  }
}
function acquireSessionLock(state) {
  const path=join(state,'session.lock');
  for(let i=0;i<2;i++){
    try {const fd=openSync(path,'wx',0o600);writeFileSync(fd,JSON.stringify({pid:process.pid}));closeSync(fd);return ()=>{try{unlinkSync(path);}catch{}};}
    catch(e){
      if(e.code!=='EEXIST')throw e;
      let pid;try{pid=JSON.parse(readFileSync(path,'utf8')).pid;}catch{throw Error('The session lock cannot be read. Close Codex Gemini before repairing its session.lock file.');}
      if(!Number.isSafeInteger(pid)||pid<1)throw Error('Invalid session lock. Close Codex Gemini before repairing its session.lock file.');
      try{process.kill(pid,0);throw Error('Another Codex Gemini session is running. Close that session first.');}
      catch(active){if(active.code!=='ESRCH')throw active;}
      unlinkSync(path);
    }
  }
  throw Error('Cannot acquire the Codex Gemini session lock.');
}
export function createDailyQuotaGuard(now=Date.now){
  const blocked=new Map();let paymentBlocked=false;
  return {
    observe(e){if(e.kind==='attempt_end'&&e.http_status===402&&e.classification==='payment_required')paymentBlocked=true;if(e.kind==='attempt_end'&&e.classification==='model_daily_limit')blocked.set(e.model,Number.isFinite(e.retry_after_ms)&&e.retry_after_ms>0?now()+e.retry_after_ms:Infinity);},
    check(model){if(paymentBlocked)throw Object.assign(Error('Google reported payment required. No new API request was sent. Check project billing before restarting this session.'),{status:402,classification:'payment_required'});const until=blocked.get(model);if(until>now())throw Object.assign(Error(`${model}: Google reported the daily model quota exhausted. No new API request was sent. Wait for the quota reset or select another available model with /model.`),{status:429,classification:'known_model_daily_limit'});if(until)blocked.delete(model);},
  };
}
export function localThreadTitle(body){
  const user=body.messages?.filter(m=>m.role==='user').map(m=>typeof m.content==='string'?m.content:Array.isArray(m.content)?m.content.filter(p=>p.type==='text').map(p=>p.text).join('\n'):'').join('\n')||'';
  const source=user.includes('User prompt:\n')?user.split('User prompt:\n').at(-1):'';
  const title=[...source.replace(/[\x00-\x1f\x7f]/g,' ').replace(/\s+/g,' ').trim()].slice(0,60).join('')||'Gemini 대화';
  return {model:body.model,attempts:0,result:{choices:[{finish_reason:'stop',message:{role:'assistant',content:JSON.stringify({title})}}],usage:{prompt_tokens:0,completion_tokens:0,total_tokens:0}}};
}
export async function main(args=process.argv.slice(2)) {
  const apiKey=process.env.GEMINI_API_KEY;delete process.env.GEMINI_API_KEY;
  const release=validateRelease(JSON.parse(readFileSync(join(root,'release.json'),'utf8')));
  verifyRuntime(join(root,'runtime'),release.runtime_sha256);
  const install=JSON.parse(readFileSync(join(root,'installation.json'),'utf8'));
  if(({x64:'x86_64-pc-windows-msvc',arm64:'aarch64-pc-windows-msvc'})[install.arch]!==install.target)throw Error('Invalid installed architecture.');
  const native=join(root,'upstream','vendor',install.target,'bin','codex.exe');
  if(!existsSync(native))throw Error('Pinned Codex executable is missing. Run the installer again.');
  const inspected=optionArguments(args);
  if(inspected.includes('--verify-install')){verifyBundledSkill(root);console.log(`Codex Gemini ${release.distribution?.version||"development"} ${release.status}; official Codex ${release.codex_version}; ${install.arch}; transport hashes OK.`);return 0;}
  const launcher=launcherArguments(args);
  const options=parseArguments(launcher.args),infoOnly=inspected.some(arg=>['--help','-h','--version','-V'].includes(arg));
  const state=join(process.env.LOCALAPPDATA||dirname(root),'CodexGeminiCLI','state');
  if(infoOnly){
    if(inspected.includes('--help')||inspected.includes('-h'))console.log('Gemini launcher: models | model [ID] | /model inside Codex | --model ID | --max-calls N | --session-minutes N');
    const codexHome=join(state,'codex-home');mkdirSync(codexHome,{recursive:true,mode:0o700});
    const child=spawn(native,options.args,{windowsHide:true,stdio:'inherit',env:nativeEnvironment({codexHome,token:'information-only',target:install.target})});
    return await new Promise((resolve,reject)=>{child.once('error',()=>reject(Error('Cannot start the pinned Codex executable.')));child.once('exit',code=>resolve(code??1));});
  }
  if(typeof apiKey!=='string'||apiKey.length<10||/\s/.test(apiKey))throw Error('Gemini key is unavailable. Run codex-gemini.cmd through the installed launcher.');
  mkdirSync(state,{recursive:true,mode:0o700});const unlock=acquireSessionLock(state);
  let bridge,liveCaller,artifactLinks,webService;
  try {
    const saved=readSelection(state,release.model,apiKey);
    let model=saved.model,metadata=null,available;
    try{available=await listModels(apiKey,{signal:AbortSignal.timeout(10000)});}
    catch(error){
      if(launcher.mode==='list'||launcher.selection!==null)throw error;
      console.error('Model catalog refresh unavailable; /model contains only the saved model for this session.');
      available=[{id:model,inputTokenLimit:saved.inputTokenLimit}];
    }
    if(launcher.mode==='list'||launcher.selection!==null){
      if(launcher.mode==='list'){console.log(available.map(m=>m.id+(m.id===saved.model?' [current]':'')).join('\n'));console.log('Listed text/code candidates; generation access and tool support are checked when selected.');return 0;}
      model=launcher.selection==='pick'?await pickModel(available,saved.model):launcher.selection;
      if(model===null)return 0;
      metadata=available.find(m=>m.id===model);
      if(!metadata)throw Error('Selected model is not in the current text-generation catalog. No settings changed.');
    }
    if(!available.some(m=>m.id===model))available.unshift({id:model,inputTokenLimit:saved.inputTokenLimit});
    metadata=available.find(m=>m.id===model);
    // All native-menu models share a conversation home. Signature ownership is checked by the bridge.
    const selectedState=state;
    const codexHome=join(selectedState,'codex-home');mkdirSync(codexHome,{recursive:true,mode:0o700});
    installBundledSkill(root,codexHome);
    const quotaGuard=createDailyQuotaGuard();
    const token=randomBytes(32).toString('hex'),budget=createSessionBudget(options);
    const {gate,defer:deferModel}=createPersistentRateGates({state,apiKey});
    const nativeDeadlines=new Map();
    const log=createRecorder(join(state,'logs',new Date().toISOString().replace(/[:.]/g,'-')),{secrets:[apiKey,token]});
    log.event({kind:'session_start',version:release.distribution?.version,approval_policy:'on-request',release:release.status,model,policy:release.policy,spacing_ms:release.spacing_ms,max_calls:options.maxCalls,duration_ms:options.durationMs});
    if(launcher.selection!==null&&(model!==saved.model||!saved.verified||launcher.mode==='save')){
      console.error(`Checking ${model}: tool call + tool result (normally 2 generations; at most 12 including retries).`);
      const check=await probeModel({apiKey,model,policy:release.policy,budget,beforeAttempt:gate,onEvent:e=>log.event({request_kind:'model_probe',...e})});
      console.error(`Model check passed (${check.attempts} API attempts).`);
    }
    if(launcher.persist)saveSelection(state,model,apiKey,(metadata?metadata.inputTokenLimit:saved.inputTokenLimit));
    if(launcher.mode==='save'){console.log(`Saved model: ${model}. Start codex-gemini to use it. Use /model inside Codex to switch during a conversation.`);return 0;}
    liveCaller=createLiveCaller({apiKey,budget,acceptTranscript:verifiedNarrative,onEvent:e=>log.event(e)});
    const limit=(metadata?metadata.inputTokenLimit:saved.inputTokenLimit);
    const contextWindow=Math.min(128000,...available.map(m=>Number.isSafeInteger(m.inputTokenLimit)&&m.inputTokenLimit>=4096?m.inputTokenLimit:128000));
    artifactLinks=await createArtifactLinks({workspace:process.cwd()});
    bridge=await createBridge({apiKey,token,model,cache:scopedToolCache(selectedState,apiKey,e=>log.event(e)),allowedModels:available.map(m=>m.id),streamProgress:true,stopOnLocalPolicyError:false,friendlyErrors:true,decorateResponse:response=>artifactLinks.decorate(response),
      onProviderResult:(_result,info)=>{
        if(info.request_kind!=='thread_title')log.event({kind:'model_used',model:info.model,reasoning_effort:info.reasoning_effort,request_id:info.request_id});
      },
      onEvent:e=>log.event(e),
      callUpstream:async({body,signal,requestId,requestKind,onProgress=()=>{}})=>{
        if(requestKind==='thread_title'){log.event({kind:'local_thread_title',request_id:requestId,model:body.model});return localThreadTitle(body);}
        quotaGuard.check(body.model);
        const expired=sessionLimitError(budget);
        if(expired){log.event({kind:'session_limit',request_id:requestId,classification:expired.classification,calls:budget.calls});throw expired;}
        body=prepareSourceIdentity(reconcileToolContext(body),e=>{log.event({request_id:requestId,...e});onProgress(e);});
        const presentation=preparePresentationRequest(body);
        if(presentation){body=presentation;log.event({kind:'diagram_artifact_request',request_id:requestId});}
        const recovery=prepareRunningCommand(body)||prepareWebProgress(body)||prepareApprovalRecovery(body);
        if(recovery.reason)log.event({kind:'approval_recovery',request_id:requestId,reason:recovery.reason});
        if(body.model==='gemini-3.8-live'){
          let outcome=await liveCaller.call(recovery.body,signal,recovery.check).catch(e=>{log.event({kind:'live_caller_failure',request_id:requestId,classification:e.classification||e.name,message:String(e.message).slice(0,500)});throw e;});
          if(recovery.reason)outcome.result=rememberRepairPurpose(outcome.result,recovery.body);
          const evidence=prepareWebEvidence(body,outcome.result);
          if(evidence){log.event({kind:"web_evidence_required",request_id:requestId});outcome=await liveCaller.call(evidence.body,signal,evidence.check);outcome.result=rememberRepairPurpose(outcome.result,evidence.body);}
          const artifact=prepareArtifactEvidence(body,outcome.result);
          if(artifact){log.event({kind:'artifact_correction',errors:artifact.errors});outcome=await liveCaller.call(artifact.body,signal);outcome.result=rememberRepairPurpose(outcome.result,artifact.body);if(prepareArtifactEvidence(body,outcome.result))throw Object.assign(Error('Artifact requirements still incomplete.'),{classification:'artifact_incomplete'});}
          outcome.result=enforceSourceIdentity(body,addReadPageSources(body,outcome.result),e=>log.event({request_id:requestId,...e}));
          return outcome;
        }
        liveCaller.close();
        return withRequestDeadline(async(_request,signal)=>{
        const invoke=async(request,requestSignal,check=()=>{})=>{
          const response=await executeCall({apiKey,body:request,policy:release.policy,models:[request.model],signal:requestSignal,budget,beforeAttempt:gate,
            onEvent:e=>{log.event({request_id:requestId,request_kind:requestKind,...e});onProgress(e);quotaGuard.observe(e);if(e.http_status===429&&e.classification==='model_rate_limit')deferModel(e.model,Math.max(60000,e.retry_after_ms||0));}});
          check(response.result);return response;
        };
        const invokeGrounded=(request,requestSignal)=>executeCall({apiKey,body:request,policy:{...release.policy,id:'grounded-final-answer',maxAttempts:2},models:[request.model],signal:requestSignal,budget,beforeAttempt:gate,
          onEvent:e=>{log.event({request_id:requestId,request_kind:requestKind,...e});onProgress(e);quotaGuard.observe(e);if(e.http_status===429&&e.classification==='model_rate_limit')deferModel(e.model,Math.max(60000,e.retry_after_ms||0));}});
        const workflow=createNativeWorkflow({invoke:withToolSchemaRepair(invoke,e=>log.event({request_id:requestId,...e})),invokeGrounded,workspace:process.cwd(),onEvent:e=>log.event({request_id:requestId,...e})});
        let outcome=await workflow(recovery.body,signal).catch(e=>{const explained=explainCallError(e,budget);log.event({kind:'caller_failure',request_id:requestId,classification:explained.classification,attempts:e.attempts,calls:budget.calls});throw explained;});
        recovery.check(outcome.result);
        if(recovery.reason)outcome.result=rememberRepairPurpose(outcome.result,recovery.body);
        const reconsider=!recovery.reason&&preparePrematurePermissionRecovery(recovery.body,outcome.result);
        if(reconsider){
          log.event({kind:'approval_recovery',request_id:requestId,reason:'premature_permission_claim'});
          // One extra generation only, charged to the same session call/time budget.
          const revised=await executeCall({apiKey,body:reconsider,policy:release.policy,models:[body.model],signal,budget,beforeAttempt:gate,
            onEvent:e=>{log.event({request_id:requestId,request_kind:requestKind,...e});onProgress(e);quotaGuard.observe(e);if(e.http_status===429)deferModel(e.model,Math.max(60000,e.retry_after_ms||0));}}).catch(e=>{const explained=explainCallError(e,budget);log.event({kind:'caller_failure',request_id:requestId,classification:explained.classification,attempts:e.attempts,calls:budget.calls});throw explained;});
          revised.result=rememberRepairPurpose(revised.result,reconsider);
          revised.attempts+=outcome.attempts;outcome=revised;
          if(preparePrematurePermissionRecovery(reconsider,outcome.result))log.event({kind:'approval_recovery',request_id:requestId,reason:'permission_claim_unresolved'});
        }
        outcome.result=enforceSourceIdentity(body,addReadPageSources(body,outcome.result),e=>log.event({request_id:requestId,...e}));
        return outcome;
        },{entries:nativeDeadlines,onEvent:e=>log.event({request_id:requestId,...e})})(body,signal);
      }});
    const reviewModel=selectReviewModel(available);
    webService=await createWebService({apiKey,token,model:reviewModel,budget,prefetch:process.env.CODEX_WEB_PREFETCH!=='0',beforeAttempt:gate,onEvent:e=>log.event(e)});
    let reviewer='user';try{reviewer=savedApprovalReviewer(readFileSync(join(codexHome,'config.toml'),'utf8'));}catch{}
    if(reviewer==='auto_review'&&!reviewModel)throw Error('Automatic review requires a listed Gemini text model. Select a text model or set approvals_reviewer="user" in the dedicated config.');
    const modelCatalogPath=writeGeminiModelCatalog(join(codexHome,'model-catalog.json'),{model,models:available,contextWindow,reviewModel});
    log.event({kind:'approval_configuration',reviewer,review_model:reviewModel||null});
    let config=productionConfig({baseURL:bridge.baseURL,model,modelCatalogPath,contextWindow,reviewer}).replace('approval_policy="never"','approval_policy="on-request"').replace('sandbox_mode="read-only"','sandbox_mode="workspace-write"');
    if(!reviewModel){
      if(config.includes('[features]'))config=config.replace('[features]','[features]\nguardian_approval=false');
      else config+='\n[features]\nguardian_approval=false\n';
    }
    config+='\n[mcp_servers.gemini_web]\ncommand='+JSON.stringify(process.execPath)+'\nargs='+JSON.stringify([join(root,'src','web-mcp.mjs')])+'\nenv_vars=["CODEX_GEMINI_TOKEN"]\nstartup_timeout_sec=15\ntool_timeout_sec=120\n[mcp_servers.gemini_web.env]\nCODEX_WEB_ENDPOINT='+JSON.stringify(webService.endpoint)+'\n';
    const effort=model===saved.model&&reasoningLevels(model).includes(saved.reasoningEffort)?saved.reasoningEffort:undefined;
    if(effort)config=config.replace(/^model_reasoning_effort=.*\n/m,'');
    if(effort)config='model_reasoning_effort='+JSON.stringify(effort)+'\n'+config;
    let theme='gemini-night';
    try{const prior=readFileSync(join(codexHome,'config.toml'),'utf8');const section=prior.match(/^\[tui\]\s*\n([^]*?)(?=^\[|(?![\s\S]))/m)?.[1];const savedTheme=section?.match(/^theme\s*=\s*"([A-Za-z0-9_-]+)"/m)?.[1];if(savedTheme&&existsSync(join(codexHome,'bold-only-theme-v1.json')))theme=savedTheme;}catch{}
    mkdirSync(join(codexHome,'themes'),{recursive:true});
    writeFileSync(join(codexHome,'themes','gemini-night.tmTheme'),readFileSync(join(root,'src','gemini-night.tmTheme')));
    config+='\n[tui]\ntheme='+JSON.stringify(theme)+'\nstatus_line_use_colors=true\nfullscreen_transcript=true\ncollapse_turn_details=true\nanimations=true\n';
    writeFileSync(join(codexHome,'config.toml'),config,{mode:0o600});
    writeFileSync(join(codexHome,'bold-only-theme-v1.json'),JSON.stringify({applied:true}),{mode:0o600});
    const initialMenu=readNativeMenuSelection(join(codexHome,'config.toml'),available.map(m=>m.id));
    if(release.status!=='validated')console.error('Codex Gemini release candidate: real coding success-rate validation is incomplete.');
    console.error(`Codex Gemini ${release.distribution?.version||"development"} | Gemini: ${model} | Flash Lite: 12/min; other REST: 4/min; 1.5s minimum | up to ${release.policy.maxAttempts} attempts | local Codex backend`);
    const child=spawn(native,options.args,{windowsHide:true,cwd:process.cwd(),stdio:'inherit',env:nativeEnvironment({codexHome,token,target:install.target})});
    const ignoreInt=()=>{},terminate=()=>{try{child.kill('SIGTERM');}catch{}};
    // Windows console events reach both processes. Keep the bridge alive while
    // Codex consumes Ctrl+C; forwarding another SIGINT would double-interrupt it.
    process.on('SIGINT',ignoreInt);process.on('SIGTERM',terminate);
    let code;
    try{code=await new Promise((resolve,reject)=>{child.once('error',()=>reject(Error('Cannot start the pinned Codex executable.')));child.once('exit',code=>resolve(code??1));});}
    finally{process.removeListener('SIGINT',ignoreInt);process.removeListener('SIGTERM',terminate);}
    const chosen=readNativeMenuSelection(join(codexHome,'config.toml'),available.map(m=>m.id));
    if(chosen&&(chosen.model!==initialMenu?.model||chosen.reasoningEffort!==initialMenu?.reasoningEffort)){
      const supported=reasoningLevels(chosen.model);
      saveSelection(state,chosen.model,apiKey,available.find(m=>m.id===chosen.model)?.inputTokenLimit,supported.includes(chosen.reasoningEffort)?chosen.reasoningEffort:undefined);
    }
    log.event({kind:'session_end',exit_code:code,calls:budget.calls});return code;
  } finally {
    liveCaller?.close();await artifactLinks?.close();await webService?.close();
    if(bridge){bridge.server.closeAllConnections();await new Promise(resolve=>bridge.server.close(resolve));}
    unlock();
  }
}
if(process.argv[1]&&resolve(process.argv[1])===fileURLToPath(import.meta.url))main().then(code=>{process.exitCode=code;},e=>{console.error(e.message);process.exitCode=1;});
