import {prepareExplicitArtifactTitle,prepareTitleInvariant} from './research-caller/explicit-artifact-title.mjs';
import {selectFactualWebTools} from './research-caller/factual-web-tools.mjs';
import {rememberRepairPurpose} from './repair-context.mjs';
import {reconcileToolContext} from './tool-context.mjs';
import {preparePresentationRequest} from './presentation-request.mjs';
import {preparePrimarySourceRequest} from './research-caller/primary-source-hints.mjs';
import {prepareRetrievedGroundedAnswer as prepareGroundedAnswer,checkGroundedAnswer} from './research-caller/retrieved-evidence-answer.mjs';
import {addReadPageSources} from './web-sources.mjs';
import {prepareWebProgress,prepareWebEvidence} from './web-progress.mjs';
import {preparePrimaryDomainEvidence} from './primary-domain-evidence.mjs';
import {prepareArtifactEvidence} from './artifact-evidence.mjs';
import {prepareSvgRepair} from './research-caller/svg-repair-contained.mjs';

export function createNativeWorkflow({invoke,invokeGrounded,workspace,onEvent=()=>{},earlySeen=new Set()} ){
 return async function call(body,signal){
 const model=body.model;
 body=prepareTitleInvariant(body);
 body=selectFactualWebTools(body);
 body=reconcileToolContext(body);
 body={...body,messages:[...body.messages,{role:'system',content:'Before changing files, identify the explicit user requirements and preservation constraints. For numeric decision diagrams, make the two branch labels exact logical complements (for example, the complement of x < N is x >= N, not x > N), and keep the diagram and table consistent. Distinguish total attempts from retries after the initial attempt: N retries permits at most N+1 attempts; N total attempts permits only N-1 retries. Define the counter and its initialization before drawing any bounded retry flow. At a failed attempt, make retry and exhausted branches mutually exclusive and exhaustive, label the counter conditions explicitly, and use the requested failure outcome. Check the first failure and the last allowed failure by hand against both diagram and table. A success decision has success/failure branches; a separate remaining-budget decision handles retry/stop. SVG connectors need visible arrowheads, must end on the intended nodes, and must not pass through unrelated nodes. When a retrieved excerpt is marked truncated or ends mid-sentence at a requested fact, read the exact relevant section or next offset before asserting that fact; do not complete cut-off text from memory. Before the final answer, verify those constraints against the actual saved files and test results; fix omissions instead of reporting a successful write as task completion. The current tool schema is authoritative. Instructions may mention tools not available in this session; do not call unavailable tools or invent their names. Available tool names: '+(body.tools||[]).map(t=>t.function?.name).filter(Boolean).join(', ')+'. For local coding work, minimize avoidable model round trips. At task start, inspect the requested files and any necessary directory/runtime information together in one exec_command when they share the same permissions and workdir. Do not request a separate model turn merely for ls, then cat, then a runtime version. Once a runtime version has been verified in this session, reuse that observation unless the environment changed or execution reports a runtime problem. Make related implementation and test-file edits in one apply_patch when both edits are ready; do not split them solely by filename. Keep dependent operations, approvals, and genuinely unknown choices separate. Run the relevant tests after the final code change, and inspect the result before claiming success. Include edge cases implied by the requested behavior and preserve existing input data. When arbitrary user-provided JavaScript object keys must become own data properties, account for prototype setters such as __proto__; verify own-property presence rather than relying only on property lookup or JSON output. If the same test failure recurs, inspect the implementation and failing assertion together, reconcile them against the user request, and correct the actual cause before rerunning. Before rerunning a failing test, verify that the fixture actually satisfies the requested preconditions; distinguish a fixture error from an implementation error. Do not oscillate between incompatible fixes or weaken correct tests to claim success. Do not combine actions that require different approval scopes, skip needed inspection, or omit tests just to reduce calls.'}]};
 body=preparePrimarySourceRequest(preparePresentationRequest(body)||body);
 const g=prepareWebProgress(body);let result=await invoke(g?.body||body,signal,g?.check);
 const publisher=preparePrimaryDomainEvidence(body,result.result);if(publisher){onEvent({kind:'publisher_evidence_correction'});result=await invoke(publisher,signal);result.result=rememberRepairPurpose(result.result,publisher);}
 // Retain the model answer after actual source reads; downstream publisher, citation and claim checks still apply. No second unconditional answer-generation call.

 const evidence=prepareWebEvidence(body,result.result);if(evidence){onEvent({kind:'evidence_correction',reason:evidence.reason,proposed:result.result.choices?.[0]?.message?.content,correction:evidence.body.messages.at(-1)?.content});result=await invoke(evidence.body,signal,evidence.check);result.result=rememberRepairPurpose(result.result,evidence.body);}
 const titleRepair=prepareExplicitArtifactTitle(body,result.result,workspace);if(titleRepair){onEvent({kind:'explicit_title_correction'});result=await invoke(titleRepair,signal);result.result=rememberRepairPurpose(result.result,titleRepair);if(prepareExplicitArtifactTitle(body,result.result,workspace))throw Error('Explicit document title still incorrect');}
 const artifact=prepareArtifactEvidence(body,result.result,workspace);if(artifact){onEvent({kind:'artifact_correction',errors:artifact.errors});result=await invoke(artifact.body,signal);result.result=rememberRepairPurpose(result.result,artifact.body);if(prepareArtifactEvidence(body,result.result,workspace))throw Error('Artifact contract still incomplete');}
 const svgRepair=await prepareSvgRepair(body,result.result,workspace,onEvent);if(svgRepair){result=await invoke(svgRepair,signal);result.result=rememberRepairPurpose(result.result,svgRepair);if(await prepareSvgRepair(svgRepair,result.result,workspace,onEvent))throw Object.assign(Error('Rendered flowchart still has invalid connectors'),{status:422,classification:'artifact_validation_error'});}
 result.result=addReadPageSources(body,result.result);

 return result;
 };
}
