package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ContextObservationResearchTest {
    final ObjectMapper mapper=new ObjectMapper();
    @Test void restoresOriginalAuthorsOnBothEndpointsWithoutTrustingModelNames() throws Exception {
        var data=(ObjectNode)original();
        data.putObject("context").putObject("sourceAuthors").put("a","민아").put("b","준호");
        var answer=output();var saved=answer.deepCopy();
        var result=ContextObservationResearch.restore(answer,data,mapper);
        assertThat(result.at("/assessments/0/anchor/sourceAuthor").asText()).isEqualTo("민아");
        assertThat(result.at("/assessments/0/related/0/sourceAuthor").asText()).isEqualTo("준호");
        assertThat(answer).isEqualTo(saved);
        var legacy=ContextObservationResearch.restore(answer,original(),mapper);
        assertThat(legacy.at("/assessments/0/anchor").has("sourceAuthor")).isFalse();
        assertThat(legacy.at("/assessments/0/related/0").has("sourceAuthor")).isFalse();
        ((ObjectNode)answer.at("/assessments/0")).put("sourceAuthor","모델이 만든 이름");
        assertThatThrownBy(()->ContextObservationResearch.restore(answer,data,mapper)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void preservesSourceAuthorsAndLiteralQuotesWithoutEvaluationHints() throws Exception {
        var data=(ObjectNode)original();
        var context=data.putObject("context");
        context.putObject("sourceAuthors").put("a","민아").put("b","준호").put("absent","OUTSIDE");
        context.putArray("quotations").addObject().put("sourceId","a").put("text","예약자는 입장할 수 있다.").put("expectedSpeaker","PRIVATE_GOLD");
        context.put("expectedObservation","PRIVATE_GOLD");
        var before=data.deepCopy();
        var wire=ContextObservationResearch.input(data,mapper);
        assertThat(wire.at("/context/sourceAuthors/a").asText()).isEqualTo("민아");
        assertThat(wire.at("/context/sourceAuthors/b").asText()).isEqualTo("준호");
        assertThat(wire.at("/context/quotations/0/text").asText()).isEqualTo("예약자는 입장할 수 있다.");
        assertThat(wire.toString()).doesNotContain("PRIVATE_GOLD","OUTSIDE","expectedSpeaker");
        assertThat(ContextObservationResearch.input(wire,mapper)).isEqualTo(wire);
        assertThat(data).isEqualTo(before);
        ((ObjectNode)context.at("/quotations/0")).put("text","존재하지 않는 인용");
        assertThatThrownBy(()->ContextObservationResearch.input(data,mapper)).isInstanceOf(ReaderValidationFailure.class);
    }
    JsonNode original()throws Exception {
        return mapper.readTree("""
            {"passages":[{"id":"a","text":"예약자는 입장할 수 있다."},
              {"id":"b","text":"입장은 오후 1시부터다."}],"anchorSourceIds":["a"],
              "expectedObservation":"PRIVATE_GOLD","sources":[]}
            """);
    }
    ObjectNode output()throws Exception {
        return (ObjectNode)mapper.readTree("""
            {"assessments":[{"sourceId":"a","contextUse":"additional_context",
              "observation":"no_internal_mismatch","relatedSourceIds":["b"],
              "explanation":"입장 시간도 함께 확인하세요."}]}
            """);
    }
    @Test void singleAnchorSchemaExcludesOnlySelfAndPreservesLegacySchema()throws Exception {
        var input=original();var before=input.deepCopy();
        var wire=ContextObservationResearch.singleAnchorSchema(input,mapper);
        assertThat(wire.at("/properties/assessments/items/properties/relatedSourceIds/items/enum")).isEqualTo(mapper.readTree("[\"b\"]"));
        assertThat(wire.at("/properties/assessments/items/properties/sourceId/enum")).isEqualTo(mapper.readTree("[\"a\"]"));
        assertThat(ContextObservationResearch.schema(mapper).at("/properties/assessments/items/properties/sourceId/enum").isMissingNode()).isTrue();
        assertThat(input).isEqualTo(before);
        ((ArrayNode)input.path("anchorSourceIds")).add("b");
        assertThatThrownBy(()->ContextObservationResearch.singleAnchorSchema(input,mapper)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void noOtherPassageAllowsOnlyEmptyRelatedArray()throws Exception {
        var input=original();((ArrayNode)input.path("passages")).remove(1);
        var wire=ContextObservationResearch.singleAnchorSchema(input,mapper);
        assertThat(wire.at("/properties/assessments/items/properties/relatedSourceIds/maxItems").asInt()).isZero();
        assertThat(wire.at("/properties/assessments/items/properties/relatedSourceIds/items/enum").isMissingNode()).isTrue();
    }
    @Test void normalContextStaysSeparateFromMismatchAndTruth()throws Exception {
        var input=original();var before=input.deepCopy();var answer=output();var saved=answer.deepCopy();
        assertThat(ContextObservationResearch.input(input,mapper).toString()).doesNotContain("PRIVATE_GOLD","expectedObservation","sources");
        var result=ContextObservationResearch.restore(answer,input,mapper);
        assertThat(result.path("verificationStatus").asText()).isEqualTo("not_requested");
        assertThat(result.path("semanticQuality").asText()).isEqualTo("not_assessed");
        assertThat(result.at("/assessments/0/observation").asText()).isEqualTo("no_internal_mismatch");
        assertThat(result.at("/assessments/0/related/0/quote").asText()).isEqualTo("입장은 오후 1시부터다.");
        assertThat(input).isEqualTo(before);assertThat(answer).isEqualTo(saved);
    }
    @Test void unknownDuplicateMissingAndInventedEvidenceAreRejected()throws Exception {
        for(String kind:List.of("unknown","duplicate","missing","evidence","truth","self","empty")) {
            var answer=output();var rows=(ArrayNode)answer.path("assessments");var row=(ObjectNode)rows.get(0);
            switch(kind) {
                case "unknown" -> row.put("sourceId","unknown");
                case "duplicate" -> rows.add(row.deepCopy());
                case "missing" -> rows.removeAll();
                case "evidence" -> row.putArray("relatedSourceIds").add("unknown");
                case "truth" -> row.put("verified",true);
                case "self" -> row.putArray("relatedSourceIds").add("a");
                case "empty" -> row.putArray("relatedSourceIds");
            }
            assertThatThrownBy(()->ContextObservationResearch.restore(answer,original(),mapper)).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test void uncertaintyCanHaveNoLinkButNotAnUnsupportedMismatch()throws Exception {
        var answer=output();var row=(ObjectNode)answer.at("/assessments/0");
        row.put("contextUse","unclear").put("observation","insufficient_internal_context");row.putArray("relatedSourceIds");
        assertThat(ContextObservationResearch.restore(answer,original(),mapper).at("/assessments/0/related").isEmpty()).isTrue();
        row.put("observation","internal_mismatch");
        assertThatThrownBy(()->ContextObservationResearch.restore(answer,original(),mapper)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void replayPreflightRejectsChangedSourceOrSchemaBeforeTransport()throws Exception {
        var input=original();var request=mapper.createObjectNode();
        request.putArray("contents").addObject().put("role","user").putArray("parts").addObject()
            .put("text",mapper.writeValueAsString(ContextObservationResearch.input(input,mapper)));
        request.putObject("generationConfig").set("responseJsonSchema",ContextObservationResearch.schema(mapper));
        GroqResearchReplay.validateCaptured("context-observations",input,request,List.of(),mapper);
        var changed=input.deepCopy();((ObjectNode)changed.at("/passages/1")).put("text","다른 원문");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("context-observations",changed,request,List.of(),mapper)).isInstanceOf(IllegalArgumentException.class);
        ((ObjectNode)request.path("generationConfig")).putObject("responseJsonSchema");
        assertThatThrownBy(()->GroqResearchReplay.validateCaptured("context-observations",input,request,List.of(),mapper)).isInstanceOf(IllegalArgumentException.class);
        assertThat(GroqResearchReplay.validateOutput("context-observations",output(),input,List.of(),mapper).path("semanticQuality").asText()).isEqualTo("not_assessed");
    }
}
