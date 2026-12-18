package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Research-only rendering of authored dt/dd groups, never inferred qualifications. */
final class ContextGuardInlineDefinitions {
    private ContextGuardInlineDefinitions() {}

    static Map<String,List<Map<String,Object>>> index(EvaluationInput input) {
        var texts=ContextGuardQuoteReferences.sources(input);
        var result=new LinkedHashMap<String,List<Map<String,Object>>>();
        var listIds=new HashSet<String>();var assignedSources=new HashSet<String>();
        int listIndex=0;
        for(var list:input.context().definitionLists()) {
            String path="definition_context/"+listIndex++;
            if(list.id()==null||list.id().isBlank()||!listIds.add(list.id()))throw invalid(path+"/list_identity");
            int entryIndex=0;
            for(var entry:list.entries()) {
                String entryPath=path+"/"+entryIndex;
                if(entry.termSourceIds().isEmpty()||entry.descriptionSourceIds().isEmpty())throw invalid(entryPath+"/incomplete_entry");
                var members=new ArrayList<>(entry.termSourceIds());members.addAll(entry.descriptionSourceIds());
                for(String id:members) {
                    if(!texts.containsKey(id))throw invalid(entryPath+"/unknown_source:"+id);
                    // Repeated membership is ambiguous metadata, not permission to pick a term.
                    if(!assignedSources.add(id))throw invalid(entryPath+"/duplicate_source:"+id);
                }
                var terms=entry.termSourceIds().stream().map(id->Map.of("sourceId",id,"text",texts.get(id))).toList();
                var descriptions=entry.descriptionSourceIds().stream().map(id->Map.of("sourceId",id,"text",texts.get(id))).toList();
                for(String id:members) {
                    var group=new LinkedHashMap<String,Object>();
                    group.put("listId",list.id());group.put("entryIndex",entryIndex);
                    group.put("memberRole",entry.termSourceIds().contains(id)?"term":"description");
                    group.put("terms",terms);group.put("descriptions",descriptions);
                    result.put(id,List.of(Collections.unmodifiableMap(group)));
                }
                entryIndex++;
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static ReaderValidationFailure invalid(String path){return ContextGuardPairProbe.invalid(path);}
}
