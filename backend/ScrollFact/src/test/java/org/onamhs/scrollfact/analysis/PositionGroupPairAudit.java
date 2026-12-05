package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import java.util.*;

/** Research diagnostic only: a pair model's agreement is not a semantic certificate. */
final class PositionGroupPairAudit {
    record Conflict(String target, String group, String left, String right, String decision) {}
    static List<Conflict> inspect(JsonNode groups, JsonNode pairs, JsonNode decisions) {
        var ids = new HashMap<String, String>();
        for (var pair : pairs.path("pairs")) {
            String left=pair.path("left").path("id").asText(), right=pair.path("right").path("id").asText();
            if(left.isBlank() || right.isBlank() || left.equals(right)
                || ids.put(pair.path("id").asText(), key(left,right))!=null) throw new IllegalArgumentException("invalid pairs");
        }
        var verdicts = new HashMap<String,String>();
        for(var row: decisions) {
            var key=ids.get(row.path("pairId").asText());
            var decision=row.path("decision").asText();
            if(key==null || !Set.of("merge","separate","uncertain").contains(decision)
                || verdicts.put(key,decision)!=null) throw new IllegalArgumentException("invalid decisions");
        }
        var result=new ArrayList<Conflict>();
        for(var target:groups) for(var group:target.path("groups")) {
            var positions=group.path("positions");
            for(int i=0;i<positions.size();i++) for(int j=i+1;j<positions.size();j++) {
                String left=positions.get(i).path("id").asText(),right=positions.get(j).path("id").asText();
                var decision=verdicts.getOrDefault(key(left,right),"not_checked");
                if(!decision.equals("merge")) result.add(new Conflict(target.path("label").asText(),
                    group.path("label").asText(),left,right,decision));
            }
        }
        return List.copyOf(result);
    }
    private static String key(String left,String right) {
        return left.compareTo(right)<0 ? left.length()+":"+left+right : right.length()+":"+right+left;
    }
}
