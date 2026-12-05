package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Apply exact, nonoverlapping edits against the original draft, preserving all untouched text. */
final class NarrativeEditResearch {
    record Edit(int start,int end,String replacement) {}
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        NarrativeReviewSnapshot.verify(input,passages);
        var props=new LinkedHashMap<String,Object>();
        var allowed=input.has("questionGaps")?gapTargets(input,passages):null;
        var paragraphIds=new ArrayList<>(NarrativeRevisionResearch.targets(input,passages).keySet());
        var sourceIds=passages.stream().map(Passage::id).toList();
        if(allowed!=null&&!allowed.isEmpty()) {
            paragraphIds.removeIf(id->!allowed.containsKey(id));
            var sourceSet=new HashSet<String>();allowed.values().forEach(sourceSet::addAll);
            sourceIds=sourceIds.stream().filter(sourceSet::contains).toList();
        }
        var hintScope=hintScope(input,passages);
        if(hintScope!=null) {
            paragraphIds.removeIf(id->!hintScope.containsKey(id));
            var scopedSources=new HashSet<String>();hintScope.values().forEach(scopedSources::addAll);
            sourceIds=sourceIds.stream().filter(scopedSources::contains).toList();
        }
        props.put("paragraphId",Map.of("type","string","enum",paragraphIds));
        props.put("sourceId",Map.of("type","string","enum",sourceIds));
        for(String name:List.of("sourceQuote","issue","oldText","newText")) props.put(name,Map.of("type","string"));
        var edit=Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
        var array=new LinkedHashMap<String,Object>();array.put("type","array");array.put("items",edit);
        if(allowed!=null&&allowed.isEmpty())array.put("maxItems",0);
        return NarrativeHintReviewResearch.schema(Map.of("type","object","properties",Map.of("edits",array),"required",List.of("edits"),"additionalProperties",false),input,passages);
    }
    static Map<String,Object> input(JsonNode input,List<Passage> passages) {
        NarrativeReviewSnapshot.verify(input,passages);
        var data=new LinkedHashMap<>(NarrativeRevisionResearch.input(input,passages));
        NarrativeHintReviewResearch.hints(input,passages);
        if(input.has("reviewHints"))data.put("reviewHints",input.path("reviewHints").deepCopy());
        var units=NarrativeReadingResearch.validate(input.path("draft"),input,passages);
        if(input.has("questionGaps")) {
            gapTargets(input,passages);
            data.put("questionGaps",input.path("questionGaps").deepCopy());
        } else if(input.path("includeLiteralReviewHints").asBoolean(true))
            data.put("literalReviewHints",ReadingUnitAudit.missingLiterals(units,passages));
        if(input.path("literalAuditReview").asBoolean()) {
            var attributed=new ArrayList<ReadingNarrative.Unit>();
            for(var range:GroupedReadingResearch.ranges(input,passages)) {
                var draft=input.path("draft").path(range.id());
                var paragraphs=new ArrayList<ReadingNarrative.Paragraph>();
                for(var paragraph:draft.path("paragraphs")) {
                    var ids=new ArrayList<String>();paragraph.path("sourceIds").forEach(id->ids.add(id.asText()));
                    paragraphs.add(new ReadingNarrative.Paragraph(ids,paragraph.path("text").asText()));
                }
                attributed.add(new ReadingNarrative.Unit(range.id(),range.sourceIds(),draft.path("title").asText(),paragraphs));
            }
            data.put("literalAuditReview",Map.of("assessment","missing_literal_candidates_not_semantic_verdict",
                "hints",NarrativeLiteralAudit.missing(attributed,passages)));
        }
        if(input.has("beforeEditDraft")) {
            var before=input.path("beforeEditDraft");
            NarrativeReadingResearch.validate(before,input,passages);
            data.put("beforeEditDraft",before.deepCopy());
            data.put("temporalEditChanges",NarrativeTemporalDiffResearch.report(before,input.path("draft"),new ObjectMapper()));
        }
        return data;
    }
    static JsonNode apply(JsonNode output,JsonNode input,List<Passage> passages) {
        NarrativeReviewSnapshot.verify(input,passages);
        var targets=NarrativeRevisionResearch.targets(input,passages);var edits=output.path("edits");
        if(!edits.isArray()) throw invalid();
        var allowed=input.has("questionGaps")?gapTargets(input,passages):null;
        var hintScope=hintScope(input,passages);
        var grouped=new LinkedHashMap<String,List<Edit>>();
        for(int editIndex=0;editIndex<edits.size();editIndex++) {
            var item=edits.get(editIndex);
            if(allowed!=null&&!allowed.getOrDefault(item.path("paragraphId").asText(),Set.of()).contains(item.path("sourceId").asText()))throw invalid();
            if(hintScope!=null&&!hintScope.getOrDefault(item.path("paragraphId").asText(),Set.of()).contains(item.path("sourceId").asText()))
                throw new ReaderValidationFailure("EDIT_OUTSIDE_REVIEW_HINTS","/edits/"+editIndex+"/sourceId");
            var target=targets.get(item.path("paragraphId").asText());
            String old=item.path("oldText").asText(),replacement=item.path("newText").asText();
            if(target==null||old.isBlank()||item.path("issue").asText().isBlank()||!item.path("newText").isTextual()||old.equals(replacement)) throw invalid();
            String text=target.paragraph().path("text").asText();int start=text.indexOf(old);
            if(start<0)throw new ReaderValidationFailure("EDIT_OLD_TEXT_MISSING","/edits/"+editIndex+"/oldText");
            if(text.indexOf(old,start+1)>=0)throw new ReaderValidationFailure("EDIT_OLD_TEXT_AMBIGUOUS","/edits/"+editIndex+"/oldText");
            String source=item.path("sourceId").asText(),quote=item.path("sourceQuote").asText();
            boolean belongs=false;for(var ref:target.paragraph().path("sourceIds")) if(ref.asText().equals(source)) belongs=true;
            String location="/edits/"+editIndex;
            var sourcePassage=passages.stream().filter(p->p.id().equals(source)).findFirst();
            if(sourcePassage.isEmpty())throw new ReaderValidationFailure("UNKNOWN_BLOCK",location+"/sourceId");
            if(!belongs)throw new ReaderValidationFailure("NARRATIVE_REFERENCE_OUTSIDE_UNIT",location+"/sourceId");
            if(!item.path("sourceQuote").isTextual()||quote.isBlank())throw new ReaderValidationFailure("OUTPUT_SHAPE",location+"/sourceQuote");
            if(!sourcePassage.get().text().contains(quote))throw new ReaderValidationFailure("QUOTE_MISMATCH",location+"/sourceQuote");
            grouped.computeIfAbsent(item.path("paragraphId").asText(),ignored->new ArrayList<>()).add(new Edit(start,start+old.length(),replacement));
        }
        JsonNode draft=input.path("draft").deepCopy();
        for(var entry:grouped.entrySet()) {
            var target=targets.get(entry.getKey());var changes=entry.getValue();changes.sort(Comparator.comparingInt(Edit::start));
            int lastEnd=0;var text=target.paragraph().path("text").asText();var result=new StringBuilder();
            for(var edit:changes) {
                if(edit.start()<lastEnd) throw invalid();
                result.append(text,lastEnd,edit.start()).append(edit.replacement());lastEnd=edit.end();
            }
            result.append(text,lastEnd,text.length());
            if(result.toString().isBlank()) throw invalid();
            ((ObjectNode)draft.path(target.unitId()).path("paragraphs").get(target.index())).put("text",result.toString());
        }
        NarrativeReadingResearch.validate(draft,input,passages);
        NarrativeHintReviewResearch.validate(output,input,draft,passages);
        return draft;
    }
    private static Map<String,Set<String>> hintScope(JsonNode input,List<Passage> passages) {
        if(!input.path("restrictEditsToReviewHints").asBoolean())return null;
        var hints=NarrativeHintReviewResearch.hints(input,passages);
        if(hints.isEmpty())throw new IllegalArgumentException("Scoped edits require nonempty review hints");
        var scope=new LinkedHashMap<String,Set<String>>();
        hints.values().forEach(h->scope.computeIfAbsent(h.path("paragraphId").asText(),unused->new HashSet<>()).add(h.path("sourceId").asText()));
        return scope;
    }
    /** Restrict candidate repairs to diagnosed paragraph/source pairs; meaning still needs review. */
    private static Map<String,Set<String>> gapTargets(JsonNode input,List<Passage> passages) {
        var targets=NarrativeRevisionResearch.targets(input,passages);
        var gaps=input.path("questionGaps");if(!gaps.isArray())throw invalid();
        var allowed=new LinkedHashMap<String,Set<String>>();
        for(var gap:gaps) {
            for(String field:List.of("questionId","question","sourceAnswer","paragraphId","sourceId","sourceQuote"))
                if(!gap.path(field).isTextual()||gap.path(field).asText().isBlank())throw invalid();
            String id=gap.path("paragraphId").asText(),source=gap.path("sourceId").asText(),quote=gap.path("sourceQuote").asText();
            var target=targets.get(id);if(target==null)throw invalid();
            boolean belongs=false;for(var ref:target.paragraph().path("sourceIds"))if(ref.asText().equals(source))belongs=true;
            if(!belongs||passages.stream().noneMatch(p->p.id().equals(source)&&p.text().contains(quote)))throw invalid();
            allowed.computeIfAbsent(id,unused->new HashSet<>()).add(source);
        }
        return allowed;
    }
    private static ReaderValidationFailure invalid() {return new ReaderValidationFailure("REPAIR_CONTRACT","/edits");}
}
