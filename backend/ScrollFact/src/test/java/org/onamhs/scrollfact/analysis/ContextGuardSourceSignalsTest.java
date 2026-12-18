package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class ContextGuardSourceSignalsTest {
    final ObjectMapper json=new ObjectMapper();
    EvaluationInput input(String... texts) {
        var passages=new ArrayList<Passage>();
        for(int i=0;i<texts.length;i++)passages.add(new Passage("s"+i,"p:nth-child("+i+")",texts[i]));
        return new EvaluationInput(new DocumentInfo("https://example.test",""),passages,List.of());
    }
    ObjectNode output(ObjectNode... rows) {
        var root=json.createObjectNode();var inspections=root.putArray("inspections");
        for(var row:rows)inspections.add(row);
        return root;
    }
    ObjectNode none(String id) {
        var row=json.createObjectNode().put("sourceId",id).put("status","none").put("reason","관측 결과 설명입니다.");
        row.putArray("items");return row;
    }
    ObjectNode found(String id,String quote) {
        var row=json.createObjectNode().put("sourceId",id).put("status","found").put("reason","원문에 있는 한정 표현입니다.");
        row.putArray("items").addObject().put("quote",quote).put("kind","uncertainty").put("reason","작성된 범위를 보존합니다.");
        return row;
    }
    Set<String> strings(JsonNode values) {
        var result=new LinkedHashSet<String>();values.forEach(value->result.add(value.asText()));return result;
    }

    @Test void literalQuotesOffsetsAndIdsRemainExactAcrossBatchesAndSetOrders() {
        String text="😀 33 minutes, PlUs\n Or\tMiNuS one minute. 33 ± 1. 오차 \t범위는 1입니다.";
        var input=input(text,"다른 ± 표식");
        var selected=new LinkedHashSet<>(List.of("s1","s0"));
        var signals=ContextGuardSourceSignals.scan(input,selected);
        assertEquals(4,signals.size());
        assertEquals(List.of("PlUs\n Or\tMiNuS","±","오차 \t범위"),signals.subList(0,3).stream().map(ContextGuardSourceSignals.Signal::quote).toList());
        assertEquals(text.indexOf("PlUs"),signals.get(0).start()); // Includes the emoji's two UTF-16 units.
        assertEquals(signals.subList(0,3),ContextGuardSourceSignals.scan(input,Set.of("s0")));
        assertEquals(signals,ContextGuardSourceSignals.scan(input,new LinkedHashSet<>(List.of("s0","s1"))));
        var originals=ContextGuardQuoteReferences.sources(input);
        for(var signal:signals) {
            assertEquals(originals.get(signal.sourceId()).substring(signal.start(),signal.end()),signal.quote());
            assertEquals(ContextGuardSourceSignals.RULE_VERSION,signal.ruleVersion());
            assertEquals("source_literal_signal",signal.provenance());assertFalse(signal.semanticValidated());
        }
        assertEquals(signals.size(),signals.stream().map(ContextGuardSourceSignals.Signal::id).distinct().count());
        assertThrows(ReaderValidationFailure.class,()->ContextGuardSourceSignals.scan(input,Set.of("invented")));
    }

    @Test void regularNumbersDatesRangesAndApproximationDoNotCreateSignals() {
        var input=input("About 33 minutes, 32–34 minutes, 2026-12-07, about 5%, 1 to 3, approximately one.");
        assertTrue(ContextGuardSourceSignals.scan(input,Set.of("s0")).isEmpty());
        var result=ContextGuardConditionInventory.validate(output(none("s0")),input,json);
        assertEquals(Set.of("status","inspections","candidates","unreviewedSourceIds","unlinkedCandidateIds"),stringsOfFields(result));
        assertTrue(result.path("unreviewedSourceIds").isEmpty());
        assertSame(result,ContextGuardSourceSignals.reconcile(result,input,Set.of("s0"),json));
    }

    @Test void englishPhraseDoesNotMatchInsideWordsOrIdentifiers() {
        for(String text:List.of("surplus or minuscular","surplus or minus","plus or minuscular",
            "_plus or minus","plus or minus_","2plus or minus","plus or minus2")) {
            assertTrue(ContextGuardSourceSignals.scan(input(text),Set.of("s0")).isEmpty(),text);
        }
        for(String text:List.of("plus or minus","(PLUS OR MINUS)","33 minutes, plus or minus one minute.")) {
            var signals=ContextGuardSourceSignals.scan(input(text),Set.of("s0"));
            assertEquals(1,signals.size(),text);
            assertEquals(text.substring(signals.get(0).start(),signals.get(0).end()),signals.get(0).quote());
        }
    }

    @Test void unicodeWhitespaceRemainsInExactQuotesAndUtf16Offsets() {
        for(String whitespace:List.of("\u00a0","\u2009","\u202f","\u3000","\u00a0\u2009")) {
            String phrase="PlUs"+whitespace+"or"+whitespace+"MiNuS";
            String korean="오차"+whitespace+"범위";
            String text="😀 33 minutes, "+phrase+" one minute. "+korean+" 설명.";
            var input=input(text);var signals=ContextGuardSourceSignals.scan(input,Set.of("s0"));
            assertEquals(2,signals.size());
            assertEquals(List.of(phrase,korean),signals.stream().map(ContextGuardSourceSignals.Signal::quote).toList());
            for(var signal:signals) {
                assertEquals(text.indexOf(signal.quote()),signal.start());
                assertEquals(signal.start()+signal.quote().length(),signal.end());
                assertEquals(text.substring(signal.start(),signal.end()),signal.quote());
            }
            var result=ContextGuardConditionInventory.validate(output(found("s0",text)),input,json);
            assertTrue(result.path("unreviewedSignalIds").isEmpty());
            assertEquals(text,result.at("/candidates/0/quote").asText());
            assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(
                output(found("s0","PlUs or MiNuS")),input,json));
        }
    }

    @Test void nasaMeasurementNoneStaysVisibleWithoutDiscardingIndependentFoundEvidence() {
        String observation="The second paper uses two independent approaches based on Earth-based lightcurve and radar observations. The investigation team, led by Cristina Thomas of Northern Arizona University, arrived at two consistent measurements of the period change from the kinetic impact: 33 minutes, plus or minus one minute. This large change indicates the recoil from material excavated from the asteroid and ejected into space by the impact (known as ejecta) contributed significant momentum change to the asteroid, beyond that of the DART spacecraft itself.";
        String warning="several years at a minimum, but preferably decades";
        var input=input(warning,observation);
        var raw=output(found("s0",warning),none("s1").put("reason","두 번째 논문의 관측 및 측정 결과에 대한 설명입니다."));
        String before=raw.toString();
        var result=ContextGuardConditionInventory.validate(raw,input,json);
        assertEquals(before,raw.toString());assertEquals(raw.path("inspections"),result.path("inspections"));
        assertEquals(1,result.path("candidates").size());assertEquals(warning,result.at("/candidates/0/quote").asText());
        assertEquals(Set.of("s1"),strings(result.path("unreviewedSignalSourceIds")));
        assertEquals(Set.of("s1"),strings(result.path("unreviewedSourceIds")));
        assertEquals("plus or minus",result.at("/sourceSignals/0/quote").asText());
        assertEquals("unreviewed",result.at("/sourceSignals/0/status").asText());
        assertEquals(1,result.path("unreviewedSignalIds").size());
        assertFalse(result.at("/sourceSignals/0/semanticValidated").asBoolean());
        assertFalse(result.has("cards"));assertFalse(result.has("links"));
    }

    @Test void onlyUniqueExactSameSourceCandidateQuotesRepresentTheWholeMarker() {
        String text="Two approaches found 33 minutes, plus or minus one minute.";
        var input=input(text,text);
        for(String incomplete:List.of("Two approaches","33 minutes, plus or","plus")) {
            var result=ContextGuardConditionInventory.validate(output(found("s0",incomplete),found("s1",text)),input,json);
            assertEquals(Set.of("s0"),strings(result.path("unreviewedSignalSourceIds")));
            assertEquals("unreviewed",result.at("/sourceSignals/0/status").asText());
            assertTrue(result.at("/sourceSignals/0/representedCandidateIds").isEmpty());
            assertEquals("represented_by_candidate",result.at("/sourceSignals/1/status").asText());
            assertEquals("s1:condition-1",result.at("/sourceSignals/1/representedCandidateIds/0").asText());
            assertFalse(result.at("/sourceSignals/1/semanticValidated").asBoolean());
            assertEquals(2,result.path("candidates").size()); // No model candidate is removed or invented.
        }
    }

    @Test void repeatedQuoteCannotResolveEitherOccurrenceButUniqueWholeSourceCanRepresentBoth() {
        String quote="33 ± 1";String text=quote+" and then "+quote;
        var input=input(text);
        var ambiguous=ContextGuardConditionInventory.validate(output(found("s0",quote)),input,json);
        assertEquals(2,ambiguous.path("unreviewedSignalIds").size());
        for(var signal:ambiguous.path("sourceSignals"))assertEquals("unreviewed",signal.path("status").asText());
        var represented=ContextGuardConditionInventory.validate(output(found("s0",text)),input,json);
        assertTrue(represented.path("unreviewedSignalIds").isEmpty());assertTrue(represented.path("unreviewedSourceIds").isEmpty());
        for(var signal:represented.path("sourceSignals")) {
            assertEquals("represented_by_candidate",signal.path("status").asText());
            assertFalse(signal.path("semanticValidated").asBoolean());
        }
        assertEquals(1,represented.path("candidates").size());
        assertEquals(1,represented.path("unlinkedCandidateIds").size());
    }

    @Test void arithmeticAndTerminologyMarkersRemainPromptsWithoutInventedConditionsOrCards() {
        for(String text:List.of("The solutions are x = ±3.","The term plus or minus names the symbol.","오차 범위라는 용어를 설명하는 제목입니다.")) {
            var input=input(text);var raw=output(none("s0"));
            var result=ContextGuardConditionInventory.validate(raw,input,json);
            assertEquals(raw.path("inspections"),result.path("inspections"));
            assertEquals("none",result.at("/inspections/0/status").asText());
            assertTrue(result.path("candidates").isEmpty());assertTrue(result.path("unlinkedCandidateIds").isEmpty());
            assertEquals(1,result.path("unreviewedSignalIds").size());
            assertFalse(result.has("cards"));assertFalse(result.has("links"));
            assertFalse(result.at("/sourceSignals/0/semanticValidated").asBoolean());
        }
    }

    @Test void signalPendingIsUnionedWithMissingAndUncertainSourcesWithoutChangingReceipts() {
        var input=input("33 ± 1","Not yet understood.","Missing source receipt.");
        var uncertain=none("s1").put("status","uncertain");
        var raw=output(none("s0"),uncertain);
        var result=ContextGuardConditionInventory.validate(raw,input,json);
        assertEquals(raw.path("inspections"),result.path("inspections"));
        assertEquals(Set.of("s0","s1","s2"),strings(result.path("unreviewedSourceIds")));
        assertEquals(Set.of("s0"),strings(result.path("unreviewedSignalSourceIds")));
        var again=ContextGuardSourceSignals.reconcile(result,input,Set.of("s0","s1","s2"),json);
        assertEquals(result,again);
        // The normal downstream reconstruction keeps only inspections: signals must be re-derived.
        var restored=ContextGuardConditionInventory.validate(output(none("s0"),uncertain),input,json);
        assertEquals(result,restored);
    }

    @Test void requestOnlyAddsNeutralHintsForSelectedSourcesAndPreservesOriginalContextAndSchema()throws Exception {
        var input=input("Read more.","A result is 33 ± 1.");
        var plain=ContextGuardConditionInventory.request(input,Set.of("s0"),json);
        var hinted=ContextGuardConditionInventory.request(input,Set.of("s1"),json);
        var plainBody=json.readTree(plain.at("/contents/0/parts/0/text").asText());
        var hintedBody=json.readTree(hinted.at("/contents/0/parts/0/text").asText());
        assertEquals(Set.of("document","passages","inspectionSourceIds","context"),stringsOfFields(plainBody));
        var originalSources=new ArrayList<Map<String,Object>>();
        ContextGuardQuoteReferences.sources(input).forEach((id,text)->originalSources.add(Map.of("id",id,"text",text,
            "headingPath",input.context().headings().getOrDefault(id,List.of()))));
        assertEquals(json.writeValueAsString(Map.of("document",input.document(),"passages",originalSources,
            "inspectionSourceIds",Set.of("s0"),"context",input.context())),plain.at("/contents/0/parts/0/text").asText());
        assertTrue(plain.at("/systemInstruction/parts/0/text").asText().startsWith(FailureLessons.appendTo(ContextGuardConditionInventory.PROMPT)));
        assertTrue(plain.at("/systemInstruction/parts/0/text").asText().contains("CURRENT OUTPUT SCOPE:"));
        FailureLessons.verifyPayload(json.writeValueAsBytes(plain));
        assertEquals(plainBody.path("passages"),hintedBody.path("passages"));
        assertEquals(plainBody.path("document"),hintedBody.path("document"));
        assertEquals(plainBody.path("context"),hintedBody.path("context"));
        assertEquals(2,hintedBody.path("passages").size());
        assertEquals("A result is 33 ± 1.",hintedBody.at("/passages/1/text").asText());
        assertEquals("s1",hintedBody.at("/sourceSignals/0/sourceId").asText());
        assertFalse(hintedBody.at("/sourceSignals/0").has("status")); // Input hints are not output review receipts.
        assertFalse(hintedBody.at("/sourceSignals/0/semanticValidated").asBoolean());
        var plainRows=plain.at("/generationConfig/responseJsonSchema/properties/inspections").deepCopy();
        var hintedRows=hinted.at("/generationConfig/responseJsonSchema/properties/inspections").deepCopy();
        assertEquals(json.valueToTree(List.of("s0")),plainRows.at("/items/properties/sourceId/enum"));
        assertEquals(json.valueToTree(List.of("s1")),hintedRows.at("/items/properties/sourceId/enum"));
        ((ObjectNode)plainRows.at("/items/properties/sourceId")).remove("enum");
        ((ObjectNode)hintedRows.at("/items/properties/sourceId")).remove("enum");
        assertEquals(plainRows,hintedRows);
        assertTrue(plain.at("/generationConfig/responseJsonSchema/properties/signalReviews").isMissingNode());
        assertEquals("array",hinted.at("/generationConfig/responseJsonSchema/properties/signalReviews/type").asText());
        assertEquals(plain.at("/generationConfig/maxOutputTokens"),hinted.at("/generationConfig/maxOutputTokens"));
        FailureLessons.verifyPayload(json.writeValueAsBytes(hinted));
        assertEquals(plain.at("/systemInstruction/parts/0/text").asText(),
            hinted.at("/systemInstruction/parts/0/text").asText().replace("\n"+ContextGuardSourceSignals.REQUEST_HINT,""));
        var data=json.valueToTree(input);
        var complete=ContextGuardConditionInventory.request(input,json);
        GroqResearchReplay.validateCaptured("context-condition-inventory",data,complete,input.passages(),json);
    }

    @Test void subsetValidationDoesNotImportSignalsFromUnrequestedContextSources() {
        var input=input("Read more.","33 ± 1.");
        var result=ContextGuardConditionInventory.validate(output(none("s0")),input,Set.of("s0"),json);
        assertFalse(result.has("sourceSignals"));assertTrue(result.path("unreviewedSourceIds").isEmpty());
        var other=ContextGuardConditionInventory.validate(output(none("s1")),input,Set.of("s1"),json);
        assertEquals(Set.of("s1"),strings(other.path("unreviewedSourceIds")));
    }

    @Test void literalSignalsNeverRelaxShapeQuoteOrSourceValidation() {
        var input=input("33 ± 1.");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(output(found("s0","invented ± value")),input,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(output(none("unknown")),input,json));
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(output(none("s0"),none("s0")),input,json));
        var unexpected=output(none("s0"));unexpected.putArray("sourceSignals");
        assertThrows(ReaderValidationFailure.class,()->ContextGuardConditionInventory.validate(unexpected,input,json));
    }

    Set<String> stringsOfFields(JsonNode object) {
        var fields=new LinkedHashSet<String>();object.fieldNames().forEachRemaining(fields::add);return fields;
    }
}
