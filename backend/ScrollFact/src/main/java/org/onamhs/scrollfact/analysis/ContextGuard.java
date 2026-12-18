package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Source-local reading guidance, never an external truth or intent verdict. */
public final class ContextGuard {
    private ContextGuard() {}
    public record Quote(String sourceId,String quote) {}
    public record ReadingPoint(String label,String text,String sourceId) {}
    public record ReadingLayout(List<ReadingPoint> comparison,List<ReadingPoint> conditions) {}
    public record Card(String id,String kind,String heading,Quote anchor,List<Quote> related,String explanation,String boundary,
                       @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) ReadingLayout layout) {
        public Card(String id,String kind,String heading,Quote anchor,List<Quote> related,String explanation,String boundary) {
            this(id,kind,heading,anchor,related,explanation,boundary,null);
        }
    }
    public record Coverage(String method,List<String> reviewedSourceIds,List<String> unreviewedSourceIds) {}
    public record Report(String status,List<Card> cards,int rejected,Coverage coverage,JsonNode conditionInventory) {
        public Report(String status,List<Card> cards,int rejected){this(status,cards,rejected,null,null);}
        public Report(String status,List<Card> cards,int rejected,Coverage coverage){this(status,cards,rejected,coverage,null);}
    }
    // Source inspection cannot clear a condition-specific applicability review.
    static Report withConditionInventory(Report report,JsonNode inventory) {
        inventory=inventory.deepCopy();
        var pendingCandidates=new LinkedHashSet<String>();
        inventory.path("unlinkedCandidateIds").forEach(id->pendingCandidates.add(id.asText()));
        // A proposed relation must reach the returned cards with both actual quotes.
        // Matching source IDs alone would hide a different condition in the same paragraph.
        for(var link:missingConditionLinks(report,inventory))
            pendingCandidates.add(link.path("candidateId").asText());
        var pendingArray=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();
        pendingCandidates.forEach(pendingArray::add);
        ((com.fasterxml.jackson.databind.node.ObjectNode)inventory).set("unlinkedCandidateIds",pendingArray);
        boolean pending=!inventory.path("unreviewedSourceIds").isEmpty()
            ||!inventory.path("unlinkedCandidateIds").isEmpty()
            ||"inventory_unavailable".equals(inventory.path("status").asText());
        return new Report(pending?"partial":report.status(),report.cards(),report.rejected(),
            report.coverage(),inventory.deepCopy());
    }
    static List<JsonNode> missingConditionLinks(Report report,JsonNode inventory) {
        if(inventory==null)return List.of();
        var missing=new ArrayList<JsonNode>();
        for(var link:inventory.path("proposedLinks")) {
            String claim=link.path("claimSourceId").asText(),qualifier=link.path("qualifierSourceId").asText();
            String claimQuote=link.at("/assessment/claimQuote").asText(),qualifierQuote=link.path("qualifierQuote").asText();
            boolean represented=!claimQuote.isBlank()&&!qualifierQuote.isBlank()&&report.cards().stream().anyMatch(card->
                card.anchor().sourceId().equals(claim)&&card.anchor().quote().contains(claimQuote)
                &&card.related().stream().anyMatch(q->q.sourceId().equals(qualifier)&&q.quote().contains(qualifierQuote)));
            if(!represented)missing.add(link.deepCopy());
        }
        return List.copyOf(missing);
    }
    static List<String> sourceIds(EvaluationInput input) {
        var ids=new ArrayList<String>();
        if(!input.document().title().isBlank())ids.add("$title");
        ReadingNarrative.body(input.passages()).forEach(p->ids.add(p.id()));
        return List.copyOf(ids);
    }
    static Report reviewUnavailable(EvaluationInput input) {
        return new Report("partial",List.of(),0,new Coverage("model_review",List.of(),sourceIds(input)));
    }
    static Report withUnreviewed(Report report,EvaluationInput input,Set<String> affected,int rejected){
        if(rejected==0)return report;
        var expected=sourceIds(input);if(!expected.containsAll(affected))throw new IllegalArgumentException("Unknown failed source");
        var pending=new LinkedHashSet<>(affected);
        if(report.coverage()==null)pending.addAll(expected);else pending.addAll(report.coverage().unreviewedSourceIds());
        return new Report("partial",report.cards(),report.rejected()+rejected,new Coverage("model_review",
            expected.stream().filter(id->!pending.contains(id)).toList(),expected.stream().filter(pending::contains).toList()),report.conditionInventory());
    }
    // Coverage is a model's inspection record, not a proof of semantic completeness.
    static Report reviewed(JsonNode root,EvaluationInput input) {
        return reviewed(root,input,48,24);
    }
    /** Only for server-assembled, individually bounded review batches. */
    static Report reviewedBatches(JsonNode root,EvaluationInput input) {
        int limit=Math.max(48,sourceIds(input).size()*48);
        return reviewed(root,input,limit,limit);
    }
    private static Report reviewed(JsonNode root,EvaluationInput input,int decisionLimit,int cardLimit) {
        var expected=sourceIds(input);var inspected=new HashSet<String>();var duplicate=new HashSet<String>();
        var requiredLinks=new LinkedHashMap<String,Set<String>>();
        var rows=root.path("inspections");
        if(!rows.isArray())return reviewUnavailable(input);
        for(var row:rows) {
            String id=row.path("sourceId").asText();
            if(!expected.contains(id))return reviewUnavailable(input);
            if(!duplicate.add(id))return reviewUnavailable(input);
            String finding=row.path("finding").asText();
            var targets=row.path("relatedSourceIds");var links=new LinkedHashSet<String>();
            boolean valid=targets.isArray();
            for(var target:targets) {
                String targetId=target.asText();
                valid &= target.isTextual()&&expected.contains(targetId)&&!targetId.equals(id)&&links.add(targetId);
            }
            valid &= Set.of("no_claim","self_contained","needs_link","uncertain").contains(finding);
            valid &= finding.equals("needs_link")?!links.isEmpty():links.isEmpty();
            if(valid&&"reviewed".equals(row.path("status").asText())&&!finding.equals("uncertain")&&!row.path("reason").asText().isBlank()) {
                inspected.add(id);
                if(finding.equals("needs_link"))requiredLinks.put(id,links);
            }
        }
        var accepted=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode();int rejected=0;
        var decisions=root.path("decisions");
        if(!decisions.isArray()||decisions.size()>decisionLimit)return reviewUnavailable(input);
        for(var decision:decisions) {
            // Require each relationship dimension to be considered, including recovered candidates.
            boolean supported="supported".equals(decision.path("verdict").asText());
            for(String dimension:List.of("target","time","scope","relation"))
                supported &= decision.path(dimension).isTextual()&&!decision.path(dimension).asText().isBlank();
            if(supported)accepted.add(decision.path("card"));else {
                rejected++;
                if(!"unrelated".equals(decision.path("verdict").asText())) {
                    inspected.remove(decision.path("card").path("anchor").path("sourceId").asText());
                    for(var q:decision.path("card").path("related"))inspected.remove(q.path("sourceId").asText());
                }
            }
        }
        var checked=read(accepted,input,cardLimit);
        // Edge validity and inventory completeness are different. Missing B->C must not
        // erase a separately supported A->B; uncertainty about B still blocks its cards.
        var cards=checked.cards().stream().filter(c->inspected.contains(c.anchor().sourceId())&&c.related().stream().allMatch(q->inspected.contains(q.sourceId()))).toList();
        var complete=new HashSet<>(inspected);
        for(var entry:requiredLinks.entrySet()) {
            var linked=counterparts(cards,entry.getKey());
            if(!linked.containsAll(entry.getValue()))complete.remove(entry.getKey());
        }
        var missing=expected.stream().filter(id->!complete.contains(id)).toList();
        // A card waiting for the counterpart's inspection is pending, not rejected.
        // Its exact quote/decision stays in the accumulated review and may become visible
        // after a later batch. Coverage above continues to expose the missing review.
        int invalid=checked.rejected();
        return new Report(missing.isEmpty()&&invalid==0?"completed":"partial",cards,rejected+invalid,
            new Coverage("model_review",expected.stream().filter(complete::contains).toList(),missing));
    }
    private static Set<String> counterparts(List<Card> cards,String id) {
        var linked=new HashSet<String>();
        for(var card:cards) {
            if(card.anchor().sourceId().equals(id))card.related().forEach(q->linked.add(q.sourceId()));
            if(card.related().stream().anyMatch(q->q.sourceId().equals(id)))linked.add(card.anchor().sourceId());
        }
        return linked;
    }
    record MissingLink(String sourceId,String relatedSourceId) {}
    static List<MissingLink> missingLinks(JsonNode review,EvaluationInput input) {return missingLinks(review,input,false);}
    static List<MissingLink> missingLinks(JsonNode review,EvaluationInput input,boolean batched) {
        var report=batched?reviewedBatches(review,input):reviewed(review,input);var expected=sourceIds(input);var missing=new ArrayList<MissingLink>();
        for(var row:review.path("inspections"))if("needs_link".equals(row.path("finding").asText())) {
            String id=row.path("sourceId").asText();if(!expected.contains(id))continue;
            var linked=counterparts(report.cards(),id);
            for(var other:row.path("relatedSourceIds"))if(expected.contains(other.asText())&&!other.asText().equals(id)&&!linked.contains(other.asText()))
                missing.add(new MissingLink(id,other.asText()));
        }
        return List.copyOf(missing);
    }
    static Set<String> repairTargets(JsonNode review,EvaluationInput input) {
        // Missing inspections are unfinished work too, even when the model emitted
        // no needs_link row for them. Never infer no_claim from absence.
        var targets=new LinkedHashSet<>(reviewed(review,input).coverage().unreviewedSourceIds());
        missingLinks(review,input).forEach(link->{targets.add(link.sourceId());targets.add(link.relatedSourceId());});
        return targets;
    }
    static JsonNode checkedRepair(JsonNode original,JsonNode patch,Set<String> targets,EvaluationInput input) {
        // Validate before replacement: a malformed quote must not overwrite a valid
        // earlier edge. Reject the transaction and let the caller retain its report.
        if(!patch.path("decisions").isArray()||patch.path("decisions").size()>48)
            throw new ApiFailure(502,"context_repair_invalid","맥락 보완 응답의 형식을 검증하지 못했습니다.");
        for(var decision:patch.path("decisions")) {
            var single=com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.arrayNode().add(decision.path("card"));
            boolean valid=read(single,input).cards().size()==1
                &&Set.of("supported","unrelated","uncertain").contains(decision.path("verdict").asText());
            for(String field:List.of("target","time","scope","relation"))
                valid &= decision.path(field).isTextual()&&!decision.path(field).asText().isBlank();
            if(!valid)throw new ApiFailure(502,"context_repair_invalid","맥락 보완 응답의 원문 연결을 검증하지 못했습니다.");
        }
        return mergeRepair(original,patch,targets);
    }
    static JsonNode mergeRepair(JsonNode original,JsonNode patch,Set<String> targets) {
        if(!patch.path("inspections").isArray()||!patch.path("decisions").isArray())throw new IllegalArgumentException("repair_shape");
        var replacements=new LinkedHashMap<String,JsonNode>();
        for(var row:patch.path("inspections")) {
            String id=row.path("sourceId").asText();
            if(!targets.contains(id)||replacements.put(id,row)!=null)throw new IllegalArgumentException("repair_source");
        }
        if(!replacements.keySet().equals(targets))throw new IllegalArgumentException("repair_coverage");
        var result=original.deepCopy();var rows=((com.fasterxml.jackson.databind.node.ObjectNode)result).putArray("inspections");
        var emitted=new HashSet<String>();
        for(var row:original.path("inspections")) {
            String id=row.path("sourceId").asText();
            if(emitted.add(id))rows.add(replacements.getOrDefault(id,row));
            else if(!replacements.containsKey(id))throw new IllegalArgumentException("repair_duplicate_original");
        }
        // The previous response may not contain the source at all. Appending its
        // explicit repair inspection is essential; replacing existing rows is insufficient.
        replacements.forEach((id,row)->{if(emitted.add(id))rows.add(row);});
        var decisions=new LinkedHashMap<String,JsonNode>();
        for(var d:original.path("decisions"))decisions.put(repairIdentity(d.path("card")),d);
        var replacedIndices=new HashSet<Integer>();
        for(var d:patch.path("decisions")) {
            boolean involved=targets.contains(d.path("card").path("anchor").path("sourceId").asText());
            for(var q:d.path("card").path("related"))involved|=targets.contains(q.path("sourceId").asText());
            if(!involved) {
                // Some providers repeat preserved decisions alongside their patch.
                // An exact repeat is an idempotent no-op, not an out-of-scope edit.
                boolean unchanged=false;int previousIndex=0;
                for(var previous:original.path("decisions")) {
                    unchanged|=previous.equals(d);
                    if(d.has("replacesDecisionIndex")) {
                        var index=d.path("replacesDecisionIndex");
                        if(index.isIntegralNumber()&&index.canConvertToInt()&&index.asInt()==previousIndex) {
                            var repeated=(com.fasterxml.jackson.databind.node.ObjectNode)d.deepCopy();
                            repeated.remove("replacesDecisionIndex");
                            unchanged|=previous.equals(repeated)||repeatsWithMoreQuoteContext(previous,repeated);
                        }
                    }
                    previousIndex++;
                }
                if(unchanged)continue;
                throw new IllegalArgumentException("repair_unrelated");
            }
            if(d.has("replacesDecisionIndex")) {
                var index=d.path("replacesDecisionIndex");
                if(!index.isIntegralNumber()||!index.canConvertToInt()||index.asInt() < -1)throw new IllegalArgumentException("repair_replacement_index");
                if(index.asInt()>=0) {
                    int i=index.asInt();
                    if(i>=original.path("decisions").size()||!replacedIndices.add(i))throw new IllegalArgumentException("repair_replacement_index");
                    var old=original.path("decisions").get(i);
                    if(!old.path("verdict").asText().equals("supported")||!d.path("verdict").asText().equals("supported")
                        ||!preservesGuidanceEvidence(old.path("card"),d.path("card")))throw new IllegalArgumentException("repair_replacement_evidence");
                    decisions.remove(repairIdentity(old.path("card")));
                }
            }
            String key=repairIdentity(d.path("card"));
            if(!decisions.containsKey(key)) {
                var matches=new ArrayList<String>();
                decisions.forEach((oldKey,old)->{if(extendsGuidance(old.path("card"),d.path("card")))matches.add(oldKey);});
                // Ambiguous expansions must not collapse separate original claims.
                if(matches.size()==1)key=matches.get(0);
            }
            decisions.put(key,d);
        }
        var output=((com.fasterxml.jackson.databind.node.ObjectNode)result).putArray("decisions");decisions.values().forEach(output::add);
        return result;
    }
    private static boolean preservesGuidanceEvidence(JsonNode before,JsonNode after) {
        if(!before.path("kind").equals(after.path("kind"))||!extendsQuote(before.path("anchor"),after.path("anchor")))return false;
        for(var quote:before.path("related")) {
            boolean retained=false;
            for(var candidate:after.path("related"))retained|=extendsQuote(quote,candidate);
            if(!retained)return false;
        }
        return true;
    }
    /** Out-of-scope repeats never modify the original card, even when the model adds
     * surrounding quote context. Only exact same guidance/dimensions and same-source,
     * non-shrinking quotations qualify as an ignored repeat. */
    private static boolean repeatsWithMoreQuoteContext(JsonNode before,JsonNode after) {
        if(!extendsGuidance(before.path("card"),after.path("card")))return false;
        var normalized=after.deepCopy();
        var card=(com.fasterxml.jackson.databind.node.ObjectNode)normalized.path("card");
        card.set("anchor",before.path("card").path("anchor").deepCopy());
        card.set("related",before.path("card").path("related").deepCopy());
        return before.equals(normalized);
    }
    private static boolean extendsGuidance(JsonNode before,JsonNode after) {
        for(String field:List.of("kind","heading","explanation","boundary"))
            if(!before.path(field).equals(after.path(field)))return false;
        if(!extendsQuote(before.path("anchor"),after.path("anchor")))return false;
        var remaining=new ArrayList<JsonNode>();after.path("related").forEach(remaining::add);
        if(before.path("related").size()!=remaining.size())return false;
        for(var quote:before.path("related")) {
            var matches=new ArrayList<JsonNode>();
            for(var candidate:remaining)if(extendsQuote(quote,candidate))matches.add(candidate);
            if(matches.size()!=1)return false;
            remaining.remove(matches.get(0));
        }
        return true;
    }
    private static boolean extendsQuote(JsonNode before,JsonNode after) {
        String quote=before.path("quote").asText();
        return !quote.isBlank()&&before.path("sourceId").equals(after.path("sourceId"))
            &&after.path("quote").asText().contains(quote);
    }
    private static String repairIdentity(JsonNode card) {
        // A repair may extend an exact quote with a footnote marker. Identical guidance
        // for the same sources replaces the old version, while distinct claims survive.
        var related=new ArrayList<String>();card.path("related").forEach(q->related.add(q.path("sourceId").asText()));
        Collections.sort(related);
        return List.of(card.path("kind").asText(),card.path("heading").asText(),card.path("anchor").toString(),
            related.toString(),card.path("explanation").asText(),card.path("boundary").asText()).toString();
    }
    static Map<String,Object> reviewSchema() {
        var string=Map.of("type","string");
        return object("inspections",Map.of("type","array","items",object("sourceId",string,"status",Map.of("type","string","enum",List.of("reviewed","uncertain")),"finding",Map.of("type","string","enum",List.of("no_claim","self_contained","needs_link","uncertain")),
                "relatedSourceIds",Map.of("type","array","items",string),"reason",string)),
            "decisions",Map.of("type","array","items",object("card",schema().get("items"),"verdict",Map.of("type","string","enum",List.of("supported","unrelated","uncertain")),
                "target",string,"time",string,"scope",string,"relation",string)));
    }
    static final Set<String> KINDS=Set.of("condition","scope","attribution","uncertainty","statistic","contradiction");
    static Report unavailable(){return new Report("not_analyzed",List.of(),0);}
    static Report read(JsonNode nodes,EvaluationInput input) {return read(nodes,input,24);}
    static Report readBatches(JsonNode nodes,EvaluationInput input) {return read(nodes,input,Math.max(48,sourceIds(input).size()*48));}
    private static Report read(JsonNode nodes,EvaluationInput input,int limit) {
        if(nodes==null||nodes.isNull())return unavailable();
        if(!nodes.isArray()||nodes.size()>limit)return new Report("partial",List.of(),1);
        var texts=new HashMap<String,String>();
        ReadingNarrative.body(input.passages()).forEach(p->texts.put(p.id(),p.text()));
        texts.put("$title",input.document().title());
        var cards=new ArrayList<Card>();var seen=new HashSet<String>();int rejected=0;
        for(var n:nodes) {
            try {
                String kind=field(n,"kind",30),heading=field(n,"heading",100),explanation=field(n,"explanation",700),boundary=boundary(n);
                if(!KINDS.contains(kind))throw new IllegalArgumentException();
                Quote anchor=quote(n.path("anchor"),texts);
                if(!n.path("related").isArray()||n.path("related").isEmpty())throw new IllegalArgumentException();
                // Table cells are individual source IDs. A row's values plus its
                // exception must not be discarded because they need seven citations.
                // Bound actual quoted content instead; never truncate a condition.
                var related=new ArrayList<Quote>();var local=new HashSet<Quote>();int quotedCharacters=0;
                for(var q:n.path("related")) {
                    Quote item=quote(q,texts);
                    quotedCharacters+=item.quote().length();
                    if(quotedCharacters>12_000)throw new IllegalArgumentException();
                    if(item.equals(anchor)||!local.add(item))throw new IllegalArgumentException();
                    related.add(item);
                }
                String identity=anchor.toString()+related;
                if(!seen.add(identity))throw new IllegalArgumentException();
                cards.add(new Card("context-"+(cards.size()+1),kind,heading,anchor,List.copyOf(related),explanation,boundary,readingLayout(n,anchor,related)));
            }catch(IllegalArgumentException error){rejected++;}
        }
        return new Report(rejected==0?"completed":"partial",List.copyOf(cards),rejected);
    }
    private static ReadingLayout readingLayout(JsonNode card,Quote anchor,List<Quote> related) {
        var layout=card.path("layout");
        if(layout.isMissingNode()||layout.isNull())return null;
        if(!layout.isObject()||layout.size()!=2)throw new IllegalArgumentException();
        var allowed=new HashSet<String>();allowed.add(anchor.sourceId());related.forEach(q->allowed.add(q.sourceId()));
        var comparison=readingPoints(layout.path("comparison"),allowed,2);
        if(comparison.size()==1)throw new IllegalArgumentException();
        return new ReadingLayout(comparison,readingPoints(layout.path("conditions"),allowed,4));
    }
    private static List<ReadingPoint> readingPoints(JsonNode nodes,Set<String> sources,int max) {
        if(!nodes.isArray()||nodes.size()>max)throw new IllegalArgumentException();
        var points=new ArrayList<ReadingPoint>();
        for(var row:nodes) {
            if(!row.isObject()||row.size()!=3)throw new IllegalArgumentException();
            var label=field(row,"label",24);var text=field(row,"text",160);var sourceId=field(row,"sourceId",200);
            if(!sources.contains(sourceId))throw new IllegalArgumentException();
            points.add(new ReadingPoint(label,text,sourceId));
        }
        return List.copyOf(points);
    }
    // An empty optional note is valid; missing/null/non-text notes remain contract errors.
    // Do not discard or silently rewrite legacy notes: stored cards preserve their original text.
    private static String boundary(JsonNode card) {
        var value=card.path("boundary");
        if(!value.isTextual()||value.asText().length()>350
                ||(!value.asText().isEmpty()&&value.asText().isBlank()))throw new IllegalArgumentException();
        return value.asText();
    }
    private static Quote quote(JsonNode n,Map<String,String> texts) {
        String id=field(n,"sourceId",200),text=field(n,"quote",1200);
        if(!texts.containsKey(id))throw new IllegalArgumentException();
        String original=originalQuote(texts.get(id),text);
        if(original==null)throw new IllegalArgumentException();
        return new Quote(id,original);
    }
    // Restore typography only, then return the actual original substring. Never fuzzy-match words,
    // numbers, negation, or a different source. Ambiguous typography-only matches remain rejected.
    static String originalQuote(String source,String proposed) {
        if(source.contains(proposed))return proposed;
        String normalized=quoteTypography(source),needle=quoteTypography(proposed);
        int at=normalized.indexOf(needle);
        if(needle.isEmpty()||at<0||normalized.indexOf(needle,at+1)>=0)return null;
        return source.substring(at,at+proposed.length());
    }
    private static String quoteTypography(String text) {
        return text.replace('‘','\'').replace('’','\'').replace('“','"').replace('”','"').replace('\u00a0',' ');
    }
    private static String field(JsonNode n,String name,int max) {
        var v=n.path(name);if(!v.isTextual()||v.asText().isBlank()||v.asText().length()>max)throw new IllegalArgumentException();return v.asText();
    }
    static Map<String,Object> schema() {
        var string=Map.of("type","string");var quote=object("sourceId",string,"quote",string);
        return Map.of("type","array","items",object("kind",Map.of("type","string","enum",KINDS.stream().sorted().toList()),
            "heading",string,"anchor",quote,"related",Map.of("type","array","items",quote),"explanation",string,"boundary",string));
    }
    static Map<String,Object> object(Object...fields) {
        var p=new LinkedHashMap<String,Object>();for(int i=0;i<fields.length;i+=2)p.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",p,"required",new ArrayList<>(p.keySet()),"additionalProperties",false);
    }
}
