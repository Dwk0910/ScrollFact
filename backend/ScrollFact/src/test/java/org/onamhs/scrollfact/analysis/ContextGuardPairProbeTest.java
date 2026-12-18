package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ContextGuardPairProbeTest {
 @Test void typedRelationsPreserveInputsAndRequireExplicitConsistentClassification()throws Exception{
  var d=data();var old=ContextGuardPairProbe.request(d,f.f.input,f.json);d.put("typedPairRelations",true);
  var req=ContextGuardPairProbe.request(d,f.f.input,f.json);assertEquals(old.path("contents"),req.path("contents"));
  assertTrue(req.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties").has("relationType"));
  FailureLessons.verifyPayload(f.json.writeValueAsBytes(req));
  var out=output();assertEquals("x",ContextGuardPairProbe.validate(out,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  var row=(ObjectNode)out.at("/decisions/0");row.put("relationType","exception");
  assertTrue(ContextGuardPairProbe.validate(out,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  row.put("relationType","parallel_effect");assertEquals("relation_type",ContextGuardPairProbe.validate(out,d,f.f.input,f.json).at("/rejectedEvidence/0/reason").asText());
  row.put("verdict","no_dependency");assertTrue(ContextGuardPairProbe.validate(out,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  row.put("relationType","invented");assertFalse(ContextGuardPairProbe.validate(out,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
 }
 @Test void inconsistentRelationCannotBecomeAcceptedLink(){
  var d=data();d.put("typedPairRelations",true);var out=output();((ObjectNode)out.at("/decisions/0")).put("relationType","parallel_effect");
  assertFalse(ContextGuardPairProbe.validate(out,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  assertTrue(ContextGuardPairProbe.validate(out,data(),f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  var root=f.data();root.put("typedPairRelations",true);var batch=ContextGuardPairCoverage.automatic(root,f.f.input,f.json);
  var result=f.json.createObjectNode();var rows=result.putArray("decisions");
  for(var pair:batch.path("relationPairs"))rows.addObject().put("id",pair.path("id").asText()).put("verdict","requires_condition").put("relationType","parallel_effect").put("reason","같은 조건의 별개 결과");
  var merged=ContextGuardPairCoverage.merge(root,java.util.List.of(batch),java.util.List.of(result),f.f.input,f.json);
  assertTrue(merged.path("proposedLinks").isEmpty());assertEquals(batch.path("relationPairs").size(),merged.path("unresolvedPairIds").size());
 }
 @Test void scopeEvidenceRequiresOriginalScopeAndConsistentVerdict()throws Exception{
  var d=data();d.put("scopePairEvidence",true);var o=output();var row=(ObjectNode)o.at("/decisions/0");
  row.put("scopeRelation","narrows_outcome").put("aScopeQuote","").put("bScopeQuote",ContextGuardQuoteReferences.sources(f.f.input).get("exception"));
  assertTrue(ContextGuardPairProbe.validate(o,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  row.put("verdict","no_dependency");
  assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  row.put("verdict","requires_condition").put("bScopeQuote","invented scope");
  assertEquals("scope_evidence",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/rejectedEvidence/0/reason").asText());
  var request=ContextGuardPairProbe.request(d,f.f.input,f.json);
  assertTrue(request.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties").has("scopeRelation"));
 }
 @Test void scopeAlreadyStatedNeedsLocalEvidenceAndAbsentFieldsRemainPending(){
  var d=data();d.put("scopePairEvidence",true);var o=output();
  assertFalse(ContextGuardPairProbe.validate(o,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  ((ObjectNode)o.at("/decisions/0")).put("scopeRelation","already_stated").put("aScopeQuote","").put("bScopeQuote","");
  assertFalse(ContextGuardPairProbe.validate(o,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
 }
 final ContextGuardConditionLinkerTest f=new ContextGuardConditionLinkerTest();
 ObjectNode data(){var d=f.data();d.putArray("relationPairs").addObject().put("id","x").put("a","claim").put("b","exception").put("expected","PRIVATE_EVALUATION");return d;}
 ObjectNode output(){var o=f.json.createObjectNode();o.putArray("decisions").addObject().put("id","x").put("verdict","requires_condition").put("reason","공개 링크 예외가 열람 범위를 제한함");return o;}
 @Test void projectionPreservesOriginalButNeverLeaksExpectedVerdict()throws Exception{
  var r=ContextGuardPairProbe.request(data(),f.f.input,f.json);
  assertFalse(r.toString().contains("PRIVATE_EVALUATION"));
  assertEquals(3,f.json.readTree(r.at("/contents/0/parts/0/text").asText()).path("sources").size());
  GroqResearchReplay.validateCaptured("context-pair-probe",data(),r,f.f.input.passages(),f.json);
 }
 @Test void inlineTextsComeFromOriginalAndKeepSchemaAndPairIdentities()throws Exception{
  var data=data();var baseline=ContextGuardPairProbe.request(data,f.f.input,f.json);data.put("inlinePairSources",true);
  ((ObjectNode)data.at("/relationPairs/0")).put("aText","FORGED_TEXT");
  var req=ContextGuardPairProbe.request(data,f.f.input,f.json);var supplied=f.json.readTree(req.at("/contents/0/parts/0/text").asText());
  assertEquals(ContextGuardQuoteReferences.sources(f.f.input).get("claim"),supplied.at("/pairs/0/aText").asText());
  assertEquals("x",supplied.at("/pairs/0/id").asText());assertFalse(req.toString().contains("FORGED_TEXT"));assertFalse(req.toString().contains("PRIVATE_EVALUATION"));
  assertEquals(baseline.path("systemInstruction"),req.path("systemInstruction"));assertEquals(baseline.path("generationConfig"),req.path("generationConfig"));
  GroqResearchReplay.validateCaptured("context-pair-probe",data,req,f.f.input.passages(),f.json);
 }
 @Test void validDecisionIsNotDocumentCoverageAndMissingPairStaysPending(){
  var r=ContextGuardPairProbe.validate(output(),data(),f.f.input,f.json);assertEquals("diagnostic_not_document_coverage",r.path("status").asText());
  var o=output();((ArrayNode)o.path("decisions")).removeAll();assertEquals("x",ContextGuardPairProbe.validate(o,data(),f.f.input,f.json).at("/unresolvedPairIds/0").asText());
 }
 @Test void rejectsUnknownAndDuplicatePairsOrInvalidSelfPairs(){
  var o=output();((ArrayNode)o.path("decisions")).add(o.at("/decisions/0").deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.validate(o,data(),f.f.input,f.json));
  var d=data();((ObjectNode)d.at("/relationPairs/0")).put("b","claim");assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.request(d,f.f.input,f.json));
  var foreign=output();((ObjectNode)foreign.at("/decisions/0")).put("id","unknown");assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.validate(foreign,data(),f.f.input,f.json));
 }
 ObjectNode evidenceOutput(){
  var o=output();var row=(ObjectNode)o.at("/decisions/0");var s=ContextGuardQuoteReferences.sources(f.f.input);
  row.put("aQuote",s.get("claim")).put("bQuote",s.get("exception")).put("aMeaning","기본 열람 범위를 설명함").put("bEffect","공개 링크의 예외 범위를 설명함");return o;
 }
 @Test void groundedEvidenceUsesOriginalSourcesAndRemainsDiagnostic()throws Exception{
  var d=data();d.put("groundedPairEvidence",true);var req=ContextGuardPairProbe.request(d,f.f.input,f.json);
  assertTrue(req.at("/generationConfig/responseJsonSchema/properties/decisions/items/properties").has("aQuote"));
  assertFalse(req.toString().contains("PRIVATE_EVALUATION"));
  GroqResearchReplay.validateCaptured("context-pair-probe",d,req,f.f.input.passages(),f.json);
  assertEquals("diagnostic_not_document_coverage",ContextGuardPairProbe.validate(evidenceOutput(),d,f.f.input,f.json).path("status").asText());
 }
 @Test void groundedEvidenceRejectsInventedAndWrongSideQuotes(){
  var d=data();d.put("groundedPairEvidence",true);var o=evidenceOutput();
  ((ObjectNode)o.at("/decisions/0")).put("aQuote","NOT IN ORIGINAL");
  assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  var switched=evidenceOutput();((ObjectNode)switched.at("/decisions/0")).put("aQuote",switched.at("/decisions/0/bQuote").asText());
  assertEquals("evidence_a",ContextGuardPairProbe.validate(switched,d,f.f.input,f.json).at("/rejectedEvidence/0/reason").asText());
 }
 @Test void negativeVerdictsAlsoNeedEvidenceAndMissingPairsRemainPending(){
  var d=data();d.put("groundedPairEvidence",true);var o=evidenceOutput();var row=(ObjectNode)o.at("/decisions/0");row.put("verdict","no_dependency");row.remove("bEffect");
  assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  ((ArrayNode)o.path("decisions")).removeAll();assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
 }
 @Test void statementSpansPreserveAllCharactersIncludingAbbreviationsAndKorean(){
  for(String text:java.util.List.of("Dr. Kim keeps version 1.2. It may change.\nNext condition!","변경을 보존합니다. 취소하면 제거됩니다.\n조건: 원문 그대로")){
   var spans=ContextGuardPairProbe.statements("s",text);var reconstructed=new StringBuilder();int cursor=0;
   for(var span:spans){assertEquals(cursor,span.get("start"));cursor=(Integer)span.get("end");reconstructed.append(span.get("text"));}
   assertEquals(text,reconstructed.toString());assertEquals(text.length(),cursor);
  }
 }
 @Test void statementReceiptOmissionsAndContradictoryVerdictStayPending(){
  var d=data();d.put("statementPairEvidence",true);var o=output();var row=(ObjectNode)o.at("/decisions/0");var observations=row.putArray("bObservations");
  assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  for(var s:ContextGuardPairProbe.statements("exception",ContextGuardQuoteReferences.sources(f.f.input).get("exception")))observations.addObject().put("statementId",(String)s.get("id")).put("effect","해당 조건을 설명함").put("verdict","no_dependency");
  assertEquals("x",ContextGuardPairProbe.validate(o,d,f.f.input,f.json).at("/unresolvedPairIds/0").asText());
  row.put("verdict","no_dependency");assertTrue(ContextGuardPairProbe.validate(o,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
  ((ObjectNode)observations.get(0)).put("verdict","uncertain");assertFalse(ContextGuardPairProbe.validate(o,d,f.f.input,f.json).path("unresolvedPairIds").isEmpty());
 }
 @Test void statementReceiptRejectsForeignAndDuplicateIds(){
  var d=data();d.put("statementPairEvidence",true);var o=output();var arr=((ObjectNode)o.at("/decisions/0")).putArray("bObservations");
  var first=arr.addObject().put("statementId","foreign").put("effect","조건").put("verdict","no_dependency");
  assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.validate(o,d,f.f.input,f.json));
  first.put("statementId","exception:s1");arr.add(first.deepCopy());assertThrows(ReaderValidationFailure.class,()->ContextGuardPairProbe.validate(o,d,f.f.input,f.json));
 }
 ObjectNode referencedData(){var d=data();d.put("groundedPairEvidence",true).put("referencedPairEvidence",true);return d;}
 ObjectNode referencedOutput(){var o=output();var row=(ObjectNode)o.at("/decisions/0");row.put("aMeaning","원문 상태").put("bEffect","조건");row.putObject("aReference").put("startPart",0).put("endPart",0);row.putObject("bReference").put("startPart",0).put("endPart",0);return o;}
 @Test void referencesRestoreOnlyTheAuthoritativePairSides()throws Exception{
  var d=referencedData();var r=ContextGuardPairProbe.request(d,f.f.input,f.json);var input=f.json.readTree(r.at("/contents/0/parts/0/text").asText());
  assertTrue(input.path("quoteParts").has("claim"));assertFalse(r.toString().contains("PRIVATE_EVALUATION"));
  GroqResearchReplay.validateCaptured("context-pair-probe",d,r,f.f.input.passages(),f.json);
  var validated=ContextGuardPairProbe.validate(referencedOutput(),d,f.f.input,f.json);
  assertTrue(validated.path("unresolvedPairIds").isEmpty());assertEquals(ContextGuardQuoteReferences.parts(ContextGuardQuoteReferences.sources(f.f.input).get("claim")).get(0).text(),validated.at("/restoredEvidence/0/aQuote").asText());
 }
 @Test void referencesRejectForeignSourceFieldsAndNonIntegralOrOutOfRangeIndices(){
  var d=referencedData();
  for(ObjectNode bad:java.util.List.of(f.json.createObjectNode().put("startPart",0).put("endPart",0).put("sourceId","exception"),f.json.createObjectNode().put("startPart",0.5).put("endPart",0),f.json.createObjectNode().put("startPart",0).put("endPart",999))){
   var o=referencedOutput();((ObjectNode)o.at("/decisions/0")).set("aReference",bad);
   var result=ContextGuardPairProbe.validate(o,d,f.f.input,f.json);assertEquals("x",result.at("/unresolvedPairIds/0").asText());assertTrue(result.path("restoredEvidence").isEmpty());
  }
 }
 @Test void sharedRestorerPreservesDecorativeGlyphsAndUnicodeExactly(){
  String original="Caption \uf0c1 😀";var ref=f.json.createObjectNode().put("sourceId","caption").put("startPart",0).put("endPart",0);
  assertEquals(original,ContextGuardQuoteReferences.restoreQuote(ref,java.util.Map.of("caption",original)).path("quote").asText());
 }
 @Test void pairDiagnosticsIncludeFullRequiredLessonsAndOptionalTaskLastOrder()throws Exception {
  var data=data();var first=ContextGuardPairProbe.request(data,f.f.input,f.json);
  assertDoesNotThrow(()->FailureLessons.verifyPayload(f.json.writeValueAsBytes(first)));
  data.put("taskPromptLast",true);var last=ContextGuardPairProbe.request(data,f.f.input,f.json);
  assertEquals(first.path("contents"),last.path("contents"));assertEquals(first.path("generationConfig"),last.path("generationConfig"));
  assertDoesNotThrow(()->FailureLessons.verifyPayload(f.json.writeValueAsBytes(last)));
  assertTrue(last.at("/systemInstruction/parts/0/text").asText().indexOf(FailureLessons.MARKER)<last.at("/systemInstruction/parts/0/text").asText().indexOf(ContextGuardPairProbe.PROMPT));
 }

}
