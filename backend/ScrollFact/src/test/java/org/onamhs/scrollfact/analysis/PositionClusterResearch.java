package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Research grouping assigns stable position IDs; interpretation and original quotes stay server-owned. */
final class PositionClusterResearch {
    /** Whole-result counts: target totals cannot be summed into unique commenters or people. */
    static JsonNode summary(JsonNode targets,ObjectMapper mapper) {
        if(!targets.isArray())throw invalid();
        var positions=new HashSet<String>();
        var kindCounts=new TreeMap<String,Integer>();
        for(String kind:List.of("assessment","proposal","question","explanation","unclassified"))kindCounts.put(kind,0);
        var targetMemberships=new TreeMap<String,Integer>();var groupMemberships=new TreeMap<String,Integer>();
        int groupCount=0;
        for(var target:targets) {
            if(!target.path("groups").isArray())throw invalid();
            var targetComments=new HashSet<String>();
            for(var group:target.path("groups")) {
                groupCount++;var groupComments=new HashSet<String>();
                if(!group.path("positions").isArray())throw invalid();
                for(var position:group.path("positions")) {
                    String id=position.path("id").asText(),comment=position.path("commentId").asText();
                    if(id.isBlank()||comment.isBlank()||!positions.add(id))throw invalid();
                    String kind=position.path("kind").asText();
                    if(!kindCounts.containsKey(kind))kind="unclassified";
                    kindCounts.merge(kind,1,Integer::sum);
                    targetComments.add(comment);groupComments.add(comment);
                }
                groupComments.forEach(id->groupMemberships.merge(id,1,Integer::sum));
            }
            targetComments.forEach(id->targetMemberships.merge(id,1,Integer::sum));
        }
        var result=mapper.createObjectNode().put("countBasis","positions").put("isPeopleCount",false).put("isVoteCount",false)
            .put("positionCount",positions.size()).put("uniqueCommentCount",targetMemberships.size())
            .put("targetCount",targets.size()).put("groupCount",groupCount)
            .put("targetCommentMembershipCount",targetMemberships.values().stream().mapToInt(Integer::intValue).sum())
            .put("groupCommentMembershipCount",groupMemberships.values().stream().mapToInt(Integer::intValue).sum());
        result.set("commentsAcrossMultipleTargets",mapper.valueToTree(targetMemberships.entrySet().stream().filter(e->e.getValue()>1).map(Map.Entry::getKey).toList()));
        result.set("commentsAcrossMultipleGroups",mapper.valueToTree(groupMemberships.entrySet().stream().filter(e->e.getValue()>1).map(Map.Entry::getKey).toList()));
        result.set("entryKindCounts",mapper.valueToTree(kindCounts));
        result.put("kindClassificationBasis","model_interpretation_not_verified");
        return result;
    }
    private static Map<String,Object> object(LinkedHashMap<String,Object> fields) {
        return Map.of("type","object","properties",fields,"required",new ArrayList<>(fields.keySet()),"additionalProperties",false);
    }
    static Map<String,Object> schema() {
        var group=new LinkedHashMap<String,Object>();group.put("label",Map.of("type","string"));
        group.put("positionIds",Map.of("type","array","items",Map.of("type","string")));
        var target=new LinkedHashMap<String,Object>();target.put("label",Map.of("type","string"));
        target.put("groups",Map.of("type","array","items",object(group)));
        var root=new LinkedHashMap<String,Object>();root.put("targets",Map.of("type","array","items",object(target)));
        return object(root);
    }
    static JsonNode validate(JsonNode output,JsonNode input,ObjectMapper mapper) {
        var positions=new LinkedHashMap<String,JsonNode>();
        for(var position:input.path("positions")) {
            String id=position.path("id").asText();
            if(id.isBlank()||position.path("commentId").asText().isBlank()||positions.put(id,position)!=null)throw invalid();
        }
        var targets=output.path("targets");
        if(!output.isObject()||output.size()!=1||!targets.isArray())throw invalid();
        var result=mapper.createArrayNode();var assigned=new HashSet<String>();
        for(var target:targets) {
            if(target.size()!=2||!target.path("label").isTextual()||target.path("label").asText().isBlank()||!target.path("groups").isArray()||target.path("groups").isEmpty())throw invalid();
            var restored=result.addObject().put("label",target.path("label").asText()).put("countBasis","positions");
            var groups=restored.putArray("groups");var commentIds=new HashSet<String>();var memberships=new LinkedHashMap<String,Integer>();int count=0;
            for(var group:target.path("groups")) {
                if(group.size()!=2||group.path("label").asText().isBlank()||!group.path("positionIds").isArray()||group.path("positionIds").isEmpty())throw invalid();
                var row=groups.addObject().put("label",group.path("label").asText());var entries=row.putArray("positions");var authors=new HashSet<String>();
                for(var ref:group.path("positionIds")) {
                    String id=ref.asText();var position=positions.get(id);
                    if(!ref.isTextual()||position==null||!assigned.add(id))throw invalid();
                    entries.add(position.deepCopy());authors.add(position.path("commentId").asText());commentIds.add(position.path("commentId").asText());count++;
                }
                authors.forEach(id -> memberships.merge(id, 1, Integer::sum));
                row.put("positionCount",entries.size()).put("commentCount",authors.size());
            }
            restored.put("positionCount",count).put("commentCount",commentIds.size());
            var overlap=restored.putArray("overlappingCommentIds");
            memberships.entrySet().stream().filter(entry -> entry.getValue()>1)
                .map(Map.Entry::getKey).sorted().forEach(overlap::add);
            restored.put("groupCommentMembershipCount",memberships.values().stream().mapToInt(Integer::intValue).sum());
            // Disjoint comments are not necessarily disjoint authors or representative votes.
            restored.put("commentGroupsDisjoint",overlap.isEmpty());
        }
        if(!assigned.equals(positions.keySet()))throw invalid();
        return result;
    }
    private static ReaderValidationFailure invalid(){return new ReaderValidationFailure("INVALID_PERSPECTIVE","/targets");}
}
