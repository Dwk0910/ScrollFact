package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Research-only combined narrative, per-source judgments and comment perspectives. */
final class ContextReadingResearch {
    record SourceJudgment(String id,List<Check> checks) {}
    record Result(List<ReadingNarrative.Unit> readingUnits,List<SourceJudgment> sourceJudgments,List<Perspective> perspectives) {}
    static JsonNode schema(EvaluationInput input,ObjectMapper mapper) {
        var schema=new GeminiQuoteReferences(input).schema(mapper,input);
        var block=(ObjectNode)schema.at("/properties/blocks/items");
        ((ObjectNode)block.path("properties")).remove(List.of("kind","title","summary"));
        block.set("required",mapper.valueToTree(List.of("id","checks")));
        var props=mapper.createObjectNode();
        props.set("readingUnits",mapper.valueToTree(ReadingNarrative.schema(ReadingNarrative.body(input.passages()))));
        props.set("blocks",schema.at("/properties/blocks"));props.set("perspectives",schema.at("/properties/perspectives"));
        schema.set("properties",props);schema.set("required",mapper.valueToTree(List.of("readingUnits","blocks","perspectives")));
        return schema;
    }
    static Map<String,Object> data(EvaluationInput input) {
        var data=new LinkedHashMap<String,Object>(ReferenceReaderResearch.data(input));
        data.put("context",input.context());return data;
    }
    static String prompt(String narrativePrompt) {
        String judgments=ReaderContract.INSTRUCTIONS.substring(ReaderContract.INSTRUCTIONS.indexOf("각 본문에서 사실 주장"));
        return narrativePrompt+"\n"+judgments+"\n"+GeminiQuoteReferences.INSTRUCTIONS+"\n이 통합 계약에서는 원문 passages 대신 blocks가 제공됩니다. sourceKind=article인 blocks의 segments를 연결한 텍스트가 해설할 본문입니다. readingUnits는 본문만 연속 의미 단위로 묶습니다. 댓글은 perspectives 및 blocks의 checks로 분석합니다. 출력 blocks는 입력의 모든 id와 checks만 가집니다. 블록별 summary/title/kind는 만들지 않습니다. 친절한 해설은 readingUnits.paragraphs에 한 번만 작성합니다. readingUnits와 blocks와 perspectives를 모두 반환하세요. 구절 판단과 관점 구분 때문에 해설의 사실·조건을 생략하지 마세요. sourceIds에는 원문 block id를 사용합니다.";
    }
    static Result validate(JsonNode output,EvaluationInput input,ObjectMapper mapper) throws Exception {
        var drafts=new ArrayList<ReadingNarrative.Draft>();
        if(!output.path("readingUnits").isArray())throw ReaderContract.invalid("UNIT_SHAPE","/readingUnits");
        for(var unit:output.path("readingUnits"))drafts.add(mapper.treeToValue(unit,ReadingNarrative.Draft.class));
        var units=ReadingNarrative.validate(drafts,ReadingNarrative.body(input.passages()));
        var restored=output.deepCopy();new GeminiQuoteReferences(input).restore(restored);
        var original=new HashMap<String,Passage>();input.passages().forEach(p->original.put(p.id(),p));
        var judgments=new ArrayList<SourceJudgment>();var structuralBlocks=new ArrayList<Block>();
        for(var block:restored.path("blocks")) {
            var id=block.path("id").asText();var source=original.get(id);
            if(source==null)throw ReaderContract.invalid("UNKNOWN_BLOCK","/blocks/id");
            var checks=new ArrayList<Check>();for(var check:block.path("checks"))checks.add(mapper.treeToValue(check,Check.class));
            judgments.add(new SourceJudgment(id,List.copyOf(checks)));
            // Existing validation is reused with original text as an internal placeholder, never presented as AI prose.
            structuralBlocks.add(new Block(id,id.startsWith("comment-")?"opinion":"body","structural-validation",source.text(),checks));
        }
        var perspectives=new ArrayList<Perspective>();for(var p:restored.path("perspectives"))perspectives.add(mapper.treeToValue(p,Perspective.class));
        ReaderContract.validate(new Output(structuralBlocks,perspectives),input);
        return new Result(units,List.copyOf(judgments),List.copyOf(perspectives));
    }
}
