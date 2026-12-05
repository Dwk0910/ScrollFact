package org.onamhs.scrollfact.analysis;

import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Semantic reading units never replace the exact original passages or their selectors. */
final class ReadingUnitContract {
    record Boundary(String endSourceId, String title, String summary) {}
    record Draft(List<String> sourceIds, String title, String summary) {}
    record Unit(String id, List<String> sourceIds, String title, String summary) {}
    static List<Unit> validate(List<Draft> drafts, List<Passage> passages) {
        var body = passages.stream().filter(p -> !p.id().startsWith("comment-") && !p.id().startsWith("image-")).toList();
        if (drafts == null || drafts.size() > body.size() || (!body.isEmpty() && drafts.isEmpty())) throw invalid("UNIT_COVERAGE", "/readingUnits");
        var units = new ArrayList<Unit>(); int cursor = 0;
        for (int i=0;i<drafts.size();i++) {
            var d=drafts.get(i);String path="/readingUnits/"+i;
            if (d==null || d.sourceIds()==null || d.sourceIds().isEmpty() || d.title()==null || d.title().isBlank()
                || d.summary()==null || d.summary().isBlank()) throw invalid("UNIT_SHAPE",path);
            for (String id:d.sourceIds()) {
                if (cursor>=body.size() || !body.get(cursor).id().equals(id)) throw invalid("UNIT_COVERAGE",path+"/sourceIds");
                cursor++;
            }
            units.add(new Unit("reading-unit-"+(i+1),List.copyOf(d.sourceIds()),d.title(),d.summary()));
        }
        if (cursor!=body.size()) throw invalid("UNIT_COVERAGE","/readingUnits");
        return List.copyOf(units);
    }
    static List<Unit> fromBoundaries(List<Boundary> boundaries,List<Passage> passages) {
        var body=passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).toList();
        if(boundaries==null) throw invalid("UNIT_SHAPE","/readingUnits");
        var drafts=new ArrayList<Draft>();int cursor=0;
        for(int i=0;i<boundaries.size();i++) {
            var b=boundaries.get(i);if(b==null) throw invalid("UNIT_SHAPE","/readingUnits/"+i);
            int end=-1;for(int j=cursor;j<body.size();j++) if(body.get(j).id().equals(b.endSourceId())) {end=j;break;}
            if(end<cursor) throw invalid("UNIT_COVERAGE","/readingUnits/"+i+"/endSourceId");
            drafts.add(new Draft(body.subList(cursor,end+1).stream().map(Passage::id).toList(),b.title(),b.summary()));cursor=end+1;
        }
        return validate(drafts,passages);
    }
    static Map<String,Object> boundarySchema(List<Passage> passages) {
        var ids=passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).map(Passage::id).toList();
        return Map.of("type","array","items",Map.of("type","object","properties",Map.of(
            "endSourceId",Map.of("type","string","enum",ids),"title",Map.of("type","string"),"summary",Map.of("type","string")),
            "required",List.of("endSourceId","title","summary"),"additionalProperties",false));
    }
    static Map<String,Object> schema(List<Passage> passages) {
        var ids=passages.stream().filter(p->!p.id().startsWith("comment-")&&!p.id().startsWith("image-")).map(Passage::id).toList();
        var properties=Map.of("sourceIds",Map.of("type","array","minItems",1,"items",Map.of("type","string","enum",ids)),
            "title",Map.of("type","string"),"summary",Map.of("type","string"));
        return Map.of("type","array","items",Map.of("type","object","properties",properties,"required",List.of("sourceIds","title","summary"),"additionalProperties",false));
    }
    private static ReaderValidationFailure invalid(String reason,String location) { return new ReaderValidationFailure(reason,location); }
}
