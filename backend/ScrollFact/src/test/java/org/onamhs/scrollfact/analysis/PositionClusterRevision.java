package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Reproducible research revision trace. Structural preservation does not certify meaning. */
final class PositionClusterRevision {
    private record Placement(String target, String group, Set<String> peers) {}
    static JsonNode validate(JsonNode input, JsonNode output, ObjectMapper mapper) {
        var before=PositionClusterResearch.validate(input.path("previousGrouping"),input,mapper);
        var after=PositionClusterResearch.validate(output,input,mapper);
        var oldMap=placements(before);var newMap=placements(after);
        var result=mapper.createObjectNode();
        result.set("groups",after);
        result.put("semanticVerified",false);
        var assignments=result.putArray("assignmentChanges");
        for(var id:oldMap.keySet()) {
            var old=oldMap.get(id);var now=newMap.get(id);
            if(!old.equals(now)) {
                var row=assignments.addObject().put("positionId",id);
                row.put("previousTarget",old.target()).put("target",now.target());
                row.put("previousLabel",old.group()).put("label",now.group());
                row.set("previousPeers",mapper.valueToTree(new TreeSet<>(old.peers())));
                row.set("peers",mapper.valueToTree(new TreeSet<>(now.peers())));
            }
        }
        var relationships=result.putArray("pairChanges");var ids=new ArrayList<>(oldMap.keySet());
        for(int i=0;i<ids.size();i++) for(int j=i+1;j<ids.size();j++) {
            String left=ids.get(i),right=ids.get(j);
            boolean was=oldMap.get(left).peers().contains(right),now=newMap.get(left).peers().contains(right);
            if(was!=now) relationships.addObject().put("leftId",left).put("rightId",right)
                .put("change",now?"merged":"separated");
        }
        return result;
    }
    private static SortedMap<String,Placement> placements(JsonNode groups) {
        var result=new TreeMap<String,Placement>();
        for(var target:groups) for(var group:target.path("groups")) {
            var peers=new TreeSet<String>();group.path("positions").forEach(p->peers.add(p.path("id").asText()));
            for(var id:peers) result.put(id,new Placement(target.path("label").asText(),group.path("label").asText(),Set.copyOf(peers)));
        }
        return result;
    }
}
