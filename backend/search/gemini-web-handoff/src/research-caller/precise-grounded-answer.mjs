import {prepareGroundedAnswer,checkGroundedAnswer} from '../grounded-answer.mjs';
export {checkGroundedAnswer};
export function preparePreciseGroundedAnswer(body,result,{model='gemini-3.1-flash-lite'}={}){
 const request=prepareGroundedAnswer(body,result,{model});if(!request)return null;
 request.messages[0].content+=' Preserve the scope of each claim: do not turn "these characters" or a specified subset into "all characters", or omit an exception that makes a statement true. Keep exact API type names and technical terms when translation could alter meaning. Answer the specific requested contrast, not a broader behavior. Before returning, check each factual sentence against the supplied excerpts, including conditions, negations, and exception clauses. If an excerpt is insufficient, state the precise limitation rather than filling it from memory.';
 return request;
}
