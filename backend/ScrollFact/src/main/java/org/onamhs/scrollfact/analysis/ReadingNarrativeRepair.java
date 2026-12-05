package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReadingNarrative.*;

/** A bounded structural repair. It does not certify semantic faithfulness. */
final class ReadingNarrativeRepair {
    record ParagraphEdit(int paragraphIndex,List<Paragraph> paragraphs) {}
    record Replacement(String unitId,List<ParagraphEdit> edits,List<Paragraph> additions) {}
    record Target(String unitId,List<String> sourceIds,Draft previousDraft,String validationReason,
                  List<Integer> editableParagraphIndexes,List<String> uncoveredSourceIds) {}
    record Plan(List<Draft> original,List<ReadingUnitContract.Unit> ranges,List<Target> targets) {
        List<Unit> apply(List<Replacement> replacements,List<Passage> passages) {
            if(replacements==null||replacements.size()!=targets.size()) throw invalid();
            var expected=new HashSet<>(targets.stream().map(Target::unitId).toList());
            var merged=new ArrayList<>(original);
            for(var replacement:replacements) {
                if(replacement==null||!expected.remove(replacement.unitId())) throw invalid();
                int index=-1;for(int i=0;i<ranges.size();i++) if(ranges.get(i).id().equals(replacement.unitId())){index=i;break;}
                if(index<0) throw invalid();
                var target=targets.stream().filter(t->t.unitId().equals(replacement.unitId())).findFirst().orElseThrow(ReadingNarrativeRepair::invalid);
                if(replacement.edits()==null||replacement.additions()==null)throw invalid();
                var remaining=new HashSet<>(target.editableParagraphIndexes());
                var edits=new HashMap<Integer,List<Paragraph>>();
                for(var edit:replacement.edits()) {
                    if(edit==null||!remaining.remove(edit.paragraphIndex())||edit.paragraphs()==null)throw invalid();
                    edits.put(edit.paragraphIndex(),edit.paragraphs());
                }
                if(!remaining.isEmpty())throw invalid();
                var paragraphs=new ArrayList<Paragraph>();
                var previous=original.get(index).paragraphs();
                // A repair may echo a protected paragraph appearing later in the unit.
                // Compare exact text AND ordered references; never infer semantic equivalence.
                var protectedParagraphs=new HashSet<Paragraph>();
                if(previous!=null) for(int j=0;j<previous.size();j++)
                    if(!edits.containsKey(j)) protectedParagraphs.add(previous.get(j));
                var generated=new HashSet<Paragraph>();
                if(previous!=null) for(int j=0;j<previous.size();j++) {
                    if(edits.containsKey(j)) appendGenerated(paragraphs,edits.get(j),protectedParagraphs,generated,target.sourceIds());
                    else paragraphs.add(previous.get(j));
                }
                appendGenerated(paragraphs,replacement.additions(),protectedParagraphs,generated,target.sourceIds());
                merged.set(index,new Draft(original.get(index).endSourceId(),original.get(index).title(),paragraphs));
            }
            if(!expected.isEmpty()) throw invalid();
            return ReadingNarrative.validate(merged,passages);
        }
    }
    private static void appendGenerated(List<Paragraph> result,List<Paragraph> candidates,
                                        Set<Paragraph> protectedParagraphs,Set<Paragraph> generated,List<String> allowed) {
        for(var paragraph:candidates) {
            // Malformed content must still reach the existing validator, not disappear here.
            if(!structurallyLocal(paragraph,allowed)
                ||(!protectedParagraphs.contains(paragraph)&&generated.add(paragraph))) result.add(paragraph);
        }
    }
    static Plan prepare(List<Draft> drafts,List<Passage> passages) {
        if(drafts==null) throw invalid();
        var bounds=new ArrayList<ReadingUnitContract.Boundary>();
        for(var draft:drafts) {
            if(draft==null) throw invalid();
            bounds.add(new ReadingUnitContract.Boundary(draft.endSourceId(),draft.title(),"pending"));
        }
        // Ambiguous or incomplete ranges cannot be repaired by moving source IDs around.
        var ranges=ReadingUnitContract.fromBoundaries(bounds,passages);
        var targets=new ArrayList<Target>();
        for(int i=0;i<ranges.size();i++) {
            var range=ranges.get(i);var local=passages.stream().filter(p->range.sourceIds().contains(p.id())).toList();
            try {ReadingNarrative.validate(List.of(drafts.get(i)),local,new HashSet<>(ReadingNarrative.body(passages).stream().map(Passage::id).toList()));}
            catch(ReaderValidationFailure failure){
                var editable=new ArrayList<Integer>();var covered=new HashSet<String>();
                var paragraphs=drafts.get(i).paragraphs();
                if(paragraphs!=null) for(int j=0;j<paragraphs.size();j++) {
                    var p=paragraphs.get(j);
                    if(structurallyLocal(p,range.sourceIds())) covered.addAll(p.sourceIds());
                    else editable.add(j);
                }
                targets.add(new Target(range.id(),range.sourceIds(),drafts.get(i),failure.reason,
                    List.copyOf(editable),range.sourceIds().stream().filter(id->!covered.contains(id)).toList()));
            }
        }
        if(targets.isEmpty()) throw invalid();
        return new Plan(List.copyOf(drafts),ranges,List.copyOf(targets));
    }
    static Map<String,Object> schema(Plan plan) {
        var paragraph=Map.of("type","object","properties",Map.of("sourceIds",Map.of("type","array","items",Map.of("type","string")),"text",Map.of("type","string")),"required",List.of("sourceIds","text"),"additionalProperties",false);
        var paragraphs=Map.of("type","array","items",paragraph);
        var variants=new ArrayList<Map<String,Object>>();
        for(var target:plan.targets()) {
            Map<String,Object> index=target.editableParagraphIndexes().isEmpty()?Map.of("type","integer"):
                Map.of("type","integer","enum",target.editableParagraphIndexes());
            var edit=Map.of("type","object","properties",Map.of("paragraphIndex",index,"paragraphs",paragraphs),
                "required",List.of("paragraphIndex","paragraphs"),"additionalProperties",false);
            var edits=new LinkedHashMap<String,Object>();edits.put("type","array");edits.put("items",edit);
            if(target.editableParagraphIndexes().isEmpty())edits.put("maxItems",0);
            var props=new LinkedHashMap<String,Object>();props.put("unitId",Map.of("type","string","enum",List.of(target.unitId())));
            props.put("edits",edits);
            var additions=new LinkedHashMap<String,Object>(paragraphs);
            // No existing paragraph can be edited: omitted sources require actual additions.
            if(target.editableParagraphIndexes().isEmpty()&&!target.uncoveredSourceIds().isEmpty())additions.put("minItems",1);
            props.put("additions",additions);
            variants.add(Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false));
        }
        Object item=variants.size()==1?variants.get(0):Map.of("anyOf",variants);
        return Map.of("type","object","properties",Map.of("repairs",Map.of("type","array","items",item)),"required",List.of("repairs"),"additionalProperties",false);
    }
    // Structural validity is not a semantic verdict; retain the text only during this repair.
    private static boolean structurallyLocal(Paragraph p,List<String> allowed) {
        return p!=null&&p.text()!=null&&!p.text().isBlank()&&p.sourceIds()!=null&&!p.sourceIds().isEmpty()
            &&new HashSet<>(p.sourceIds()).size()==p.sourceIds().size()&&allowed.containsAll(p.sourceIds());
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("REPAIR_CONTRACT","/readingUnits/repair");}
}
