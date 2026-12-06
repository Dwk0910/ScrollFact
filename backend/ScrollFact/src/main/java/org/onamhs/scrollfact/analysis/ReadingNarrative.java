package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Additive semantic reading layer; original passages and DOM selectors remain authoritative. */
public final class ReadingNarrative {
    private ReadingNarrative() {}
    public record Paragraph(List<String> sourceIds,String text) {}
    public record Draft(String endSourceId,String title,List<Paragraph> paragraphs) {}
    public record Completion(List<Unit> readingUnits,String model,long inputTokens,long outputTokens,ContextGuard.Report contextGuard) {
        public Completion(List<Unit> units,String model,long input,long output){this(units,model,input,output,ContextGuard.unavailable());}
    }
    public record Result(String schemaVersion, String kind, String analysisId, String snapshotId,
                         DocumentInfo document, long htmlBytes, List<Passage> passages, List<Unit> readingUnits,
                         String model, long inputTokens, long outputTokens, Scope scope, DocumentContext context, List<String> linkedSourceUrls) {}
    public record Scope(String analyzedContent, int commentsNotAnalyzed, int imagesNotAnalyzed, String verificationStatus) {}
    public record Unit(String id,List<String> sourceIds,String title,List<Paragraph> paragraphs) {
        public String text() { return String.join("\n\n",paragraphs.stream().map(Paragraph::text).toList()); }
    }
    static List<Unit> validate(List<Draft> drafts,List<Passage> passages) {
        return validate(drafts,passages,new HashSet<>(body(passages).stream().map(Passage::id).toList()));
    }
    // Repair validates a local range but retains the document's IDs for accurate diagnostics.
    static List<Unit> validate(List<Draft> drafts,List<Passage> passages,Set<String> documentIds) {
        var body=body(passages);
        if(drafts==null||drafts.size()>body.size()) throw invalid("UNIT_SHAPE","/readingUnits");
        var unique=new HashSet<String>();for(var p:body) if(!unique.add(p.id())) throw invalid("UNIT_COVERAGE","/input/passages");
        var boundaries=new ArrayList<ReadingUnitContract.Boundary>();
        for(int i=0;i<drafts.size();i++) {
            var d=drafts.get(i);
            if(d==null||d.paragraphs()==null||d.paragraphs().isEmpty()) throw invalid("UNIT_SHAPE","/readingUnits/"+i);
            boundaries.add(new ReadingUnitContract.Boundary(d.endSourceId(),d.title(),"pending"));
        }
        var ranges=ReadingUnitContract.fromBoundaries(boundaries,passages);var result=new ArrayList<Unit>();
        for(int i=0;i<drafts.size();i++) {
            var d=drafts.get(i);var range=ranges.get(i);var seen=new HashSet<String>();var paragraphs=new ArrayList<Paragraph>();
            for(int j=0;j<d.paragraphs().size();j++) {
                var p=d.paragraphs().get(j);String path="/readingUnits/"+i+"/paragraphs/"+j;
                if(p==null||p.sourceIds()==null||p.sourceIds().isEmpty()||p.text()==null||p.text().isBlank()) throw invalid("UNIT_SHAPE",path);
                var local=new HashSet<String>();
                for(int k=0;k<p.sourceIds().size();k++) {
                    String id=p.sourceIds().get(k),referencePath=path+"/sourceIds/"+k;
                    if(!documentIds.contains(id)) throw invalid("NARRATIVE_UNKNOWN_REFERENCE",referencePath);
                    if(!range.sourceIds().contains(id)) throw invalid("NARRATIVE_REFERENCE_OUTSIDE_UNIT",referencePath);
                    if(!local.add(id)) throw invalid("NARRATIVE_DUPLICATE_REFERENCE",referencePath);
                }
                seen.addAll(local);
                paragraphs.add(new Paragraph(range.sourceIds().stream().filter(local::contains).toList(),p.text()));
            }
            if(!seen.equals(new HashSet<>(range.sourceIds()))) throw invalid("NARRATIVE_MISSING_REFERENCE","/readingUnits/"+i+"/paragraphs");
            result.add(new Unit(range.id(),range.sourceIds(),d.title(),List.copyOf(paragraphs)));
        }
        return List.copyOf(result);
    }
    static List<Passage> body(List<Passage> passages) {
        return passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).toList();
    }
    static Map<String,Object> schema(List<Passage> passages) {
        var ids=body(passages).stream().map(Passage::id).toList();
        // Repeated ID enums and array bounds multiply Gemini's constrained-decoder states.
        // Membership, counts, order and complete coverage are enforced by validate(), not
        // weakened: keep the wire grammar independent of article length.
        Object idSchema=Map.of("type","string","description","An original body passage ID from the input; never invent an ID.");
        var paragraph=object("sourceIds",Map.of("type","array","items",idSchema),"text",Map.of("type","string"));
        var unit=object("endSourceId",idSchema,"title",Map.of("type","string"),"paragraphs",Map.of("type","array","items",paragraph));
        return ids.isEmpty()?Map.of("type","array","maxItems",0,"items",unit):Map.of("type","array","items",unit);
    }
    private static Map<String,Object> object(Object... fields) {
        var props=new LinkedHashMap<String,Object>();for(int i=0;i<fields.length;i+=2) props.put((String)fields[i],fields[i+1]);
        return Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);
    }
    private static ReaderValidationFailure invalid(String reason,String path){return new ReaderValidationFailure(reason,path);}
}
