package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.text.BreakIterator;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Model transport: select original spans, never ask the model to retype quotes.
 * Segments are addressable text boundaries, NOT semantic paragraphs or verified claims. */
final class ContextGuardQuoteReferences {
 record Part(int index,int start,int end,String text) {}
 record Address(int index,String text) {}
 static List<Address> addresses(String text){return parts(text).stream().map(p->new Address(p.index(),p.text())).toList();}
 static Map<String,String> sources(EvaluationInput input) {
  var result=new LinkedHashMap<String,String>();
  if(!input.document().title().isBlank())result.put("$title",input.document().title());
  for(var p:ReadingNarrative.body(input.passages()))
   if(result.putIfAbsent(p.id(),p.text())!=null)throw invalid("duplicate_source");
  return result;
 }
 static List<Part> parts(String text) {
  var result=new ArrayList<Part>();var boundary=BreakIterator.getSentenceInstance(Locale.ROOT);boundary.setText(text);
  int start=boundary.first();
  for(int end=boundary.next();end!=BreakIterator.DONE;start=end,end=boundary.next()) {
   int cursor=start;
   while(cursor<end) {
    int cut=Math.min(end,cursor+600);
    if(cut<end&&Character.isHighSurrogate(text.charAt(cut-1))&&Character.isLowSurrogate(text.charAt(cut)))cut--;
    result.add(new Part(result.size(),cursor,cut,text.substring(cursor,cut)));cursor=cut;
   }
  }
  return List.copyOf(result);
 }
 static JsonNode request(JsonNode captured,EvaluationInput input,ObjectMapper mapper)throws Exception {return request(captured,input,mapper,false);}
 static JsonNode request(JsonNode captured,EvaluationInput input,ObjectMapper mapper,boolean wholeAnchor)throws Exception {
  ObjectNode result=captured.deepCopy();var data=(ObjectNode)mapper.readTree(result.at("/contents/0/parts/0/text").asText());
  var table=mapper.createArrayNode();sources(input).forEach((id,text)->{
   var row=table.addObject().put("sourceId",id);row.set("parts",mapper.valueToTree(addresses(text)));
  });
  data.set("quoteParts",table);
  ((ObjectNode)result.at("/contents/0/parts/0")).put("text",mapper.writeValueAsString(data));
  var schema=(ObjectNode)result.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties/card/properties");
  var reference=mapper.valueToTree(Map.of("type","object","properties",Map.of(
   "sourceId",Map.of("type","string","enum",new ArrayList<>(sources(input).keySet())),
   "startPart",Map.of("type","integer","minimum",0),"endPart",Map.of("type","integer","minimum",0)),
   "required",List.of("sourceId","startPart","endPart"),"additionalProperties",false));
  schema.set("anchor",reference);((ObjectNode)schema.path("related")).set("items",reference.deepCopy());
  var system=(ObjectNode)result.at("/systemInstruction/parts/0");
  system.put("text",system.path("text").asText()+"\nQUOTE REFERENCES: For each card anchor and related quotation, output sourceId, startPart, endPart only. Select inclusive, contiguous part indices from quoteParts for that SAME source. The server restores the exact original text. Do not output or rewrite quote text. Parts are mechanical address boundaries, not new paragraphs or semantic judgments. Read all original passages and preserve relevant exceptions; select multiple adjacent parts when needed. Maximum restored quote length is 1200 UTF-16 characters. Selecting a valid reference does not establish an applicable relationship: still check the claim's subject, action, time and scope. Never link rules solely because they have similar wording.");
  if(wholeAnchor) {
   var shortIds=new ArrayList<String>();var longIds=new ArrayList<String>();
   sources(input).forEach((id,text)->{if(!text.isBlank()&&text.length()<=1200)shortIds.add(id);else longIds.add(id);});
   var choices=mapper.createArrayNode();
   if(!shortIds.isEmpty())choices.add(mapper.valueToTree(Map.of("type","object","additionalProperties",false,
       "properties",Map.of("sourceId",Map.of("type","string","enum",shortIds)),"required",List.of("sourceId"))));
   if(!longIds.isEmpty()) {
    var ranged=(ObjectNode)reference.deepCopy();
    ((ObjectNode)ranged.at("/properties/sourceId")).set("enum",mapper.valueToTree(longIds));choices.add(ranged);
   }
   if(choices.size()==1)schema.set("anchor",choices.get(0));
   else schema.set("anchor",mapper.createObjectNode().set("anyOf",choices));
   system.put("text",system.path("text").asText()+"\nPARAGRAPH ANCHORS: For the card anchor, use only {sourceId} when that source contains at most 1200 UTF-16 characters. The server quotes that whole original paragraph without alteration, matching paragraph navigation. Do not select an isolated sentence from it. For longer sources, use the existing {sourceId,startPart,endPart} format; preserve the claim and applicable exceptions and never truncate silently. Related quotations and answerEvidence still use part references. Full-paragraph addressing does not prove a correct semantic relationship; identify the actual claim in that paragraph and check the same actor, operation, time and scope.");
  }
  return result;
 }
 static JsonNode restore(JsonNode output,EvaluationInput input) {return restore(output,input,false);}
 static JsonNode restore(JsonNode output,EvaluationInput input,boolean wholeAnchor) {
  if(!output.isObject()||!output.path("decisions").isArray())throw invalid("decisions");
  var texts=sources(input);var result=output.deepCopy();
  for(var decision:result.path("decisions")) {
   if(!decision.path("card").isObject())throw invalid("card");
   var card=(ObjectNode)decision.path("card");card.set("anchor",restoreAnchor(card.path("anchor"),texts,wholeAnchor));
   if(!card.path("related").isArray())throw invalid("related");
   var related=card.path("related").deepCopy();var restored=card.putArray("related");
   for(var q:related)restored.add(restoreQuote(q,texts));
  }
  return result;
 }
 record Failure(int decisionIndex,List<String> affectedSourceIds,String reason) {}
 record Restoration(JsonNode output,List<Failure> failures) {
  Set<String> affectedSources(){var ids=new LinkedHashSet<String>();failures.forEach(f->ids.addAll(f.affectedSourceIds()));return ids;}
 }
 /** Initial review only: retain independent valid cards and explicitly track failed sources.
  * Repair remains transactional so a bad patch cannot overwrite previously valid work. */
 static Restoration restorePartial(JsonNode output,EvaluationInput input){return restorePartial(output,input,false);}
 static Restoration restorePartial(JsonNode output,EvaluationInput input,boolean wholeAnchor){
  if(!output.isObject()||!output.path("decisions").isArray()||output.path("decisions").size()>48)throw invalid("decisions");
  var result=(ObjectNode)output.deepCopy();var restored=result.putArray("decisions");var failures=new ArrayList<Failure>();var known=sources(input).keySet();int index=0;
  for(var decision:output.path("decisions")){
   var single=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();single.putArray("decisions").add(decision.deepCopy());
   try{restored.add(restore(single,input,wholeAnchor).path("decisions").get(0));}
   catch(ReaderValidationFailure failure){
    var ids=new LinkedHashSet<String>();boolean unknown=false;
    var refs=new ArrayList<JsonNode>();refs.add(decision.path("card").path("anchor"));
    var related=decision.path("card").path("related");if(!related.isArray())unknown=true;else related.forEach(refs::add);
    for(var ref:refs){String id=ref.path("sourceId").asText();if(known.contains(id))ids.add(id);else unknown=true;}
    if(unknown||ids.isEmpty())ids.addAll(known);
    failures.add(new Failure(index,List.copyOf(ids),failure.location));
   }
   index++;
  }
  return new Restoration(result,List.copyOf(failures));
 }
 private static JsonNode restoreAnchor(JsonNode ref,Map<String,String> texts,boolean wholeAnchor) {
  if(!wholeAnchor)return restoreQuote(ref,texts);
  String id=ref.path("sourceId").asText();String text=texts.get(id);
  if(text==null)throw invalid("anchor_source");
  if(text.length()>1200)return restoreQuote(ref,texts);
  if(ref.size()!=1||!ref.path("sourceId").isTextual()||text.isBlank())throw invalid("anchor_fields");
  return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode().put("sourceId",id).put("quote",text);
 }
 static JsonNode restoreQuote(JsonNode reference,Map<String,String> texts) {
  var fields=new HashSet<String>();reference.fieldNames().forEachRemaining(fields::add);
  if(!fields.equals(Set.of("sourceId","startPart","endPart"))||!reference.path("sourceId").isTextual())throw invalid("fields");
  for(String field:List.of("startPart","endPart"))
   if(!reference.path(field).isIntegralNumber()||!reference.path(field).canConvertToInt())throw invalid("index_type");
  String id=reference.path("sourceId").asText(),text=texts.get(id);
  if(text==null)throw invalid("source");var parts=parts(text);
  int first=reference.path("startPart").asInt(),last=reference.path("endPart").asInt();
  if(first<0||last<first||last>=parts.size())throw invalid("range");
  String exact=text.substring(parts.get(first).start(),parts.get(last).end());
  if(exact.isBlank()||exact.length()>1200)throw invalid("length");
  return com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode().put("sourceId",id).put("quote",exact);
 }
 private static ReaderValidationFailure invalid(String location) {
  return new ReaderValidationFailure("CONTEXT_QUOTE_REFERENCE",location);
 }
}
