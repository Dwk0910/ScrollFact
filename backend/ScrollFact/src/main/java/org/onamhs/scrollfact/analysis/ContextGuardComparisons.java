package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Literal headline/body quantity matches are mandatory comparison prompts, never truth judgments. */
final class ContextGuardComparisons {
    private static final Pattern AMOUNT=Pattern.compile("(?<![\\d.])\\d[\\d,]*(?:\\.\\d+)?\\s*(?:(?:조|억|만|천)(?:\\s*\\d[\\d,]*(?:\\.\\d+)?)?|trillion|billion|million)(?![A-Za-z])",Pattern.CASE_INSENSITIVE);
    record Pair(String id,String claimSourceId,String relatedSourceId,List<String> sharedQuantities,String claimText,String sourceText) {}
    static List<Pair> pairs(EvaluationInput input) {
        var headline=quantities(input.document().title());if(headline.isEmpty())return List.of();
        var result=new ArrayList<Pair>();
        for(var passage:ReadingNarrative.body(input.passages())) {
            var shared=new TreeSet<>(quantities(passage.text()));shared.retainAll(headline);
            if(!shared.isEmpty())result.add(new Pair("quantity:"+passage.id(),"$title",passage.id(),List.copyOf(shared),claimText(input.document().title(),shared),passage.text()));
        }
        return List.copyOf(result);
    }
    // Compound headlines often put unrelated numbers on either side of an ellipsis.
    // Keep the exact clause containing this candidate's amount; no inferred rewrite.
    private static String claimText(String title,Set<String> shared) {
        var matches=Arrays.stream(title.split("(?:…+|\\.{3,}|[;；|\\n])"))
            .map(String::strip).filter(part->quantities(part).stream().anyMatch(shared::contains)).toList();
        return matches.size()==1?matches.get(0):title;
    }
    private static Set<String> quantities(String text) {
        var values=new HashSet<String>();var m=AMOUNT.matcher(text);
        while(m.find())values.add(m.group().replaceAll("[\\s,]","").toLowerCase(Locale.ROOT));
        return values;
    }
    static Map<String,Object> schema() {
        var string=Map.of("type","string");var properties=new LinkedHashMap<String,Object>();
        // A comparison is the single source of its card, not a second independently generated decision.
        properties.put("comparisons",Map.of("type","array","items",ContextGuard.object("id",string,"claimQuote",string,"sourceQuote",string,
            "sameReferent",Map.of("type","boolean"),"claimScope",string,"sourceScope",string,
            "claimScopeQuote",string,"sourceScopeQuote",string,
            "disposition",Map.of("type","string","enum",List.of("qualifies","repeats","unrelated","uncertain")),"reason",string,
            "time",string,"heading",string,"explanation",string)));
        properties.put("decisions",((Map<?,?>)ContextGuard.reviewSchema().get("properties")).get("decisions"));
        properties.put("inspections",((Map<?,?>)ContextGuard.reviewSchema().get("properties")).get("inspections"));
        return Map.of("type","object","properties",properties,"required",List.copyOf(properties.keySet()),"additionalProperties",false);
    }
    static final String PROMPT="""
        A grammatically complete sentence is NOT automatically self_contained. This label means that
        no material qualification elsewhere in this document changes its plausible reading. Headlines are claims too.
        comparisonCandidates are literal shared-quantity matches, NOT proof of a relationship. For EVERY candidate,
        compare ONLY that candidate's exact claimText and sourceText about sharedQuantities. A different
        quantity in another clause of the full headline must NOT become this candidate's subject. Compare: who the number applies to, location/time, estimate versus realized fact,
        upper bound, assumptions and exceptions. Return exactly one comparisons receipt with exact claimQuote and
        sourceQuote. Keep both scope descriptions concrete and name the actual subject, period and certainty.
        claimScopeQuote and sourceScopeQuote are exact original scope/condition phrases, not your explanations,
        and exclude the shared quantity itself. If a scope is unstated in that original, its quote is empty.
        Never import a body condition into a headline scope. repeats requires explicit matching scope in BOTH originals;
        a headline with no explicit scope and a body with a material scope/estimate/condition is not repeats.
        A missing scope in the headline is not the same as the explicit scope in the body. If the body supplies a
        material scope/estimate/condition needed to avoid reading the headline too broadly, use qualifies.
        For qualifies, time compares the time frames, heading names the concrete qualification, and explanation
        tells the reader the actual difference in natural Korean 해요체, with no source IDs. The server builds
        the linked card directly from this receipt; do NOT repeat it in decisions. For other dispositions,
        time/heading/explanation may be empty. Include both source IDs in needs_link inspections as appropriate.
        Merely repeating a number without changing the reading is repeats. Different subjects/periods using the same
        number are unrelated. Set sameReferent=false for unrelated; uncertain if you cannot establish the relation.
        Never fabricate a card to satisfy this check. A source marked reviewed alone cannot substitute for a comparison.
        Return comparisons first, then decisions for OTHER meaningful relationships, then inspections.
        Continue inspecting nonnumeric claims throughout the document: numeric candidates are supplemental,
        not the definition of a claim or the limit of this task.
        Every supported decision must have nonempty target/time/scope/relation. When time is not the basis
        of a relationship, write "시간 차이가 이 연결의 근거는 아니에요" for time instead of an empty string. All IDs stay in reference fields, never explanations.
        Explain in natural Korean 해요체. boundary is empty. Return data conforming to the schema, not a copy of the schema.
        """;
    static ContextGuard.Report reconcile(JsonNode raw,EvaluationInput input) {
        var candidates=pairs(input);
        if(candidates.isEmpty())return ContextGuard.reviewedBatches(raw,input);
        var texts=new HashMap<String,String>();texts.put("$title",input.document().title());
        ReadingNarrative.body(input.passages()).forEach(p->texts.put(p.id(),p.text()));
        var expected=new HashMap<String,Pair>();candidates.forEach(p->expected.put(p.id(),p));
        var counts=new HashMap<String,Integer>();
        raw.path("comparisons").forEach(row->counts.merge(row.path("id").asText(),1,Integer::sum));
        var accepted=new HashSet<String>();var qualifying=new HashMap<String,JsonNode>();
        if(!raw.isObject())return ContextGuard.reviewUnavailable(input);
        var assembled=(ObjectNode)raw.deepCopy();
        if(!assembled.path("decisions").isArray())return ContextGuard.reviewUnavailable(input);
        var decisions=(ArrayNode)assembled.path("decisions");
        for(var row:raw.path("comparisons")) {
            String id=row.path("id").asText();var pair=expected.get(id);
            if(pair==null||counts.get(id)!=1)continue;
            String disposition=row.path("disposition").asText();
            String cq=ContextGuard.originalQuote(texts.get(pair.claimSourceId()),row.path("claimQuote").asText());
            String sq=ContextGuard.originalQuote(texts.get(pair.relatedSourceId()),row.path("sourceQuote").asText());
            if(cq==null||sq==null)continue;
            boolean valid=!cq.isBlank()&&!sq.isBlank()&&texts.get(pair.claimSourceId()).contains(cq)&&texts.get(pair.relatedSourceId()).contains(sq)
                &&row.path("sameReferent").isBoolean();
            valid &= pair.sharedQuantities().stream().anyMatch(q->quantities(cq).contains(q)&&quantities(sq).contains(q));
            for(String f:List.of("claimScope","sourceScope","reason"))valid &= row.path(f).isTextual();
            valid &= !row.path("reason").asText().isBlank();
            String claimScopeQuote=row.path("claimScopeQuote").asText(),sourceScopeQuote=row.path("sourceScopeQuote").asText();
            valid &= row.path("claimScopeQuote").isTextual()&&row.path("sourceScopeQuote").isTextual()
                &&ContextGuard.originalQuote(texts.get(pair.claimSourceId()),claimScopeQuote)!=null&&ContextGuard.originalQuote(texts.get(pair.relatedSourceId()),sourceScopeQuote)!=null;
            if(disposition.equals("repeats"))valid &= !claimScopeQuote.isBlank()&&!sourceScopeQuote.isBlank();
            boolean same=row.path("sameReferent").asBoolean();
            valid &= disposition.equals("unrelated")?!same:Set.of("qualifies","repeats").contains(disposition)&&same;
            if(!valid)continue;
            if(disposition.equals("qualifies")) {
                for(String f:List.of("time","heading","explanation"))valid &= row.path(f).isTextual()&&!row.path(f).asText().isBlank();
                if(!valid)continue;
                // No guessed prose or second generation: adapt the model's one grounded decision to the existing contract.
                var decision=decisions.addObject().put("verdict","supported").put("target",row.path("claimScope").asText())
                    .put("time",row.path("time").asText()).put("scope",row.path("sourceScope").asText()).put("relation",row.path("reason").asText());
                var card=decision.putObject("card").put("kind","scope").put("heading",row.path("heading").asText())
                    .put("explanation",row.path("explanation").asText()).put("boundary","");
                card.putObject("anchor").put("sourceId",pair.claimSourceId()).put("quote",cq);
                card.putArray("related").addObject().put("sourceId",pair.relatedSourceId()).put("quote",sq);
                var exact=(ObjectNode)row.deepCopy();exact.put("claimQuote",cq).put("sourceQuote",sq);qualifying.put(id,exact);
            }else accepted.add(id);
        }
        var report=ContextGuard.reviewedBatches(assembled,input);
        for(var entry:qualifying.entrySet()) {
            var pair=expected.get(entry.getKey());var row=entry.getValue();
            if(report.cards().stream().anyMatch(card->card.anchor().sourceId().equals(pair.claimSourceId())
                &&card.anchor().quote().contains(row.path("claimQuote").asText())
                &&card.related().stream().anyMatch(q->q.sourceId().equals(pair.relatedSourceId())&&q.quote().contains(row.path("sourceQuote").asText()))))accepted.add(entry.getKey());
        }
        var pending=new LinkedHashSet<String>();
        candidates.stream().filter(p->!accepted.contains(p.id())).forEach(p->{pending.add(p.claimSourceId());pending.add(p.relatedSourceId());});
        return ContextGuard.withUnreviewed(report,input,pending,candidates.size()-accepted.size());
    }
}
