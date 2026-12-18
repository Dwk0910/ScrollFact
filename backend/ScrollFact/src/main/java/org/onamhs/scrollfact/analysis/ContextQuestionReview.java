package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Experimental answer grounding. Address validation is not semantic verification. */
final class ContextQuestionReview {
 static final String INSTRUCTION="""
  Before classifying each passage, write a concrete reader question about its central
  assertion, then answer from the COMPLETE original. Ask about the actual permission,
  outcome, demonstrated population, scope or attribution. Ask what materially limits
  the assertion, not a trivia question that can be answered by repeating its words.
  Do not assume the original establishes an unconditional promise.
  Use question, answer, answerScope and answerEvidence in each inspection.
  answerEvidence consists of exact quoteParts addresses {sourceId,startPart,endPart}.
  Include this passage as well as every other passage needed to support the answer.
  Use answerScope=external when the answer needs a material qualification or consequence
  elsewhere; finding=needs_link and relatedSourceIds must name all those other sources.
  Use answerScope=local only when the same passage already contains the relevant answer
  and no important qualifying answer elsewhere is omitted; finding=self_contained.
  Use answerScope=no_assertion with empty question/answer/evidence for mere labels;
  finding=no_claim. Use uncertain if the comparison is unfinished, never local by default.
  Do not cite unrelated background just to make an external answer. Actor, action,
  direction, population and time must match. The question must stay about the assertion
  actually made, not an invented claim. A hypothetical counterexample is not evidence.
  Write concise Korean questions and answers with no internal IDs in the prose.
  Example: for 'The coating increases durability', ask '어떤 조건에서 내구성 향상이 확인됐나요?'
  If the original only tested ceramic samples at low temperature, include that source
  and say that is the tested scope, without asserting failure for untested materials.
  A separate statement about easier cleaning does not qualify durability merely because
  it concerns the same coating. Leave that pair unlinked.
  For each external answer, also produce the required supported card using the relevant
  original quotations. A complete answer inventory without the cards is unfinished work.
  """;
 static void request(ObjectNode payload,ObjectMapper mapper) {
  var schema=(ObjectNode)payload.at("/generationConfig/responseJsonSchema/properties/inspections/items");
  var old=(ObjectNode)schema.path("properties");var props=mapper.createObjectNode();
  props.set("sourceId",old.path("sourceId"));
  props.set("question",mapper.valueToTree(Map.of("type","string")));
  props.set("answer",mapper.valueToTree(Map.of("type","string")));
  props.set("answerScope",mapper.valueToTree(Map.of("type","string","enum",List.of("local","external","no_assertion","uncertain"))));
  props.set("answerEvidence",mapper.valueToTree(Map.of("type","array","items",Map.of("type","object","additionalProperties",false,"required",List.of("sourceId","startPart","endPart"),"properties",Map.of("sourceId",Map.of("type","string"),"startPart",Map.of("type","integer","minimum",0),"endPart",Map.of("type","integer","minimum",0))))));
  old.fields().forEachRemaining(e->{if(!e.getKey().equals("sourceId"))props.set(e.getKey(),e.getValue());});schema.set("properties",props);
  ((ArrayNode)schema.path("required")).add("question").add("answer").add("answerScope").add("answerEvidence");
  var sys=(ObjectNode)payload.at("/systemInstruction/parts/0");sys.put("text",sys.path("text").asText()+"\n"+INSTRUCTION);
 }
 static JsonNode checked(JsonNode root,EvaluationInput input) {
  var result=root.deepCopy();var texts=ContextGuardQuoteReferences.sources(input);
  for(var row:result.path("inspections")) {
   if(!(row instanceof ObjectNode object))continue;
   String id=row.path("sourceId").asText(),scope=row.path("answerScope").asText();
   var evidence=new LinkedHashSet<String>();boolean valid=texts.containsKey(id)&&row.path("answerEvidence").isArray();
   try {
    for(var ref:row.path("answerEvidence")) {
     ContextGuardQuoteReferences.restoreQuote(ref,texts);evidence.add(ref.path("sourceId").asText());
    }
   }catch(RuntimeException bad){valid=false;}
   var external=new LinkedHashSet<>(evidence);external.remove(id);
   var related=new LinkedHashSet<String>();for(var value:row.path("relatedSourceIds"))related.add(value.asText());
   String expected=switch(scope){case "local"->"self_contained";case "external"->"needs_link";case "no_assertion"->"no_claim";default->"uncertain";};
   valid &= expected.equals(row.path("finding").asText()) && !scope.equals("uncertain")
       && row.path("question").isTextual()&&row.path("answer").isTextual();
   if(scope.equals("no_assertion"))valid &= evidence.isEmpty()&&related.isEmpty()&&row.path("question").asText().isEmpty()&&row.path("answer").asText().isEmpty();
   else valid &= !row.path("question").asText().isBlank()&&!row.path("answer").asText().isBlank()
       &&evidence.contains(id)&&related.equals(external)
       &&(scope.equals("external")?!external.isEmpty():scope.equals("local")&&external.isEmpty());
   // A supported outgoing card contradicts an inspection that says its answer
   // is local, or cites a different set of external sources. Incoming cards do
   // not imply that the qualification itself needs a further outgoing link.
   for(var decision:result.path("decisions")) {
    var card=decision.path("card");
    if(!decision.path("verdict").asText().equals("supported")||!card.path("anchor").path("sourceId").asText().equals(id))continue;
    valid &= scope.equals("external");
    for(var quote:card.path("related"))valid &= external.contains(quote.path("sourceId").asText());
   }
   if(!valid) {
    object.put("status","uncertain").put("finding","uncertain");object.putArray("relatedSourceIds");
    object.put("reason","질문에 대한 답과 원문 근거의 연결을 검증하지 못했습니다.");
   }
  }
  return result;
 }
}
