package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Readable DOM list context, not a claim that the members are joint conditions. */
final class ContextGuardSourceGroups {
    static List<Map<String,Object>> lists(EvaluationInput input) {
        var texts=ContextGuardQuoteReferences.sources(input);
        var result=new ArrayList<Map<String,Object>>();
        for(var list:input.context().lists()) {
            if(list.sourceIds().isEmpty()||!texts.keySet().containsAll(list.sourceIds()))continue;
            var row=new LinkedHashMap<String,Object>();
            row.put("listId",list.id());row.put("kind",list.kind());row.put("parentListId",list.parentListId());
            row.put("precedingSource",texts.containsKey(list.precedingSourceId())
                ?Map.of("sourceId",list.precedingSourceId(),"text",texts.get(list.precedingSourceId())):Map.of());
            var members=list.items().isEmpty()?list.sourceIds().stream().map(List::of).toList():list.items();
            var flattened=members.stream().flatMap(List::stream).toList();
            // Malformed grouping must not silently discard or introduce a source.
            if(!new HashSet<>(flattened).equals(new HashSet<>(list.sourceIds())))continue;
            row.put("items",members.stream().map(ids->ids.stream().map(id->Map.of(
                "sourceId",id,"text",texts.get(id),"headingPath",input.context().headings().getOrDefault(id,List.of()))).toList()).toList());
            result.add(Collections.unmodifiableMap(row));
        }
        return List.copyOf(result);
    }
}
