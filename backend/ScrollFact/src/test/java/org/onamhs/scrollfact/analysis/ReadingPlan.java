package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** A plan chooses contiguous reading ranges; its purpose is guidance, never source evidence. */
final class ReadingPlan {
    record Boundary(String endSourceId,String purpose) {}
    record Unit(String id,List<String> sourceIds,String purpose) {}
    static List<Unit> validate(List<Boundary> boundaries,List<Passage> passages) {
        if(boundaries==null) throw new ReaderValidationFailure("UNIT_SHAPE","/readingPlan");
        var drafts=new ArrayList<ReadingUnitContract.Boundary>();
        for(var boundary:boundaries) {
            if(boundary==null||boundary.purpose()==null||boundary.purpose().isBlank())
                throw new ReaderValidationFailure("UNIT_SHAPE","/readingPlan");
            drafts.add(new ReadingUnitContract.Boundary(boundary.endSourceId(),boundary.purpose(),boundary.purpose()));
        }
        return ReadingUnitContract.fromBoundaries(drafts,passages).stream()
            .map(unit->new Unit(unit.id(),unit.sourceIds(),unit.title())).toList();
    }
    static Map<String,Object> schema(List<Passage> passages) {
        var ids=passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).map(Passage::id).toList();
        var boundary=Map.of("type","object","properties",Map.of("endSourceId",Map.of("type","string"),
            "purpose",Map.of("type","string")),"required",List.of("endSourceId","purpose"),"additionalProperties",false);
        if(ids.isEmpty()) return Map.of("type","array","maxItems",0,"items",Map.of("type","object"));
        return Map.of("type","array","items",boundary);
    }
}
