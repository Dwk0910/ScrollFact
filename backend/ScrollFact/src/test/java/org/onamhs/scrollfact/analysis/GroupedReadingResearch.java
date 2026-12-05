package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Assigns response slots on the server; model sees exact source text nested under its own slot. */
final class GroupedReadingResearch {
    static List<ReadingUnitContract.Unit> ranges(JsonNode input,List<Passage> passages) {
        var boundaries=new ArrayList<ReadingUnitContract.Boundary>();
        for(var u:input.path("preparedUnits")) boundaries.add(new ReadingUnitContract.Boundary(u.path("endSourceId").asText(),"pending","pending"));
        return ReadingUnitContract.fromBoundaries(boundaries,passages);
    }
    static Map<String,Object> input(JsonNode original,List<Passage> passages) {
        var units=new LinkedHashMap<String,Object>();
        for(var range:ranges(original,passages)) {
            var local=passages.stream().filter(p->range.sourceIds().contains(p.id())).toList();
            units.put(range.id(),original.path("nestedLists").asBoolean()?nested(original,local):local.stream().map(p->source(original,p)).toList());
        }
        var data=new LinkedHashMap<String,Object>();
        data.put("document",original.path("document"));data.put("sources",original.path("sources"));data.put("units",units);
        var purposes=new LinkedHashMap<String,String>();int index=0;
        for(var prepared:original.path("preparedUnits")) {index++;if(prepared.hasNonNull("purpose"))purposes.put("reading-unit-"+index,prepared.path("purpose").asText());}
        if(!purposes.isEmpty())data.put("unitPurposes",purposes);
        if(original.has("context"))data.put("context",original.path("context"));
        if(original.has("draft")) data.put("draft",original.path("draft"));
        return data;
    }
    private static List<Object> nested(JsonNode input,List<Passage> passages) {
        var byId=new LinkedHashMap<String,Passage>();passages.forEach(p->byId.put(p.id(),p));
        var replacements=new HashMap<String,Object>();var consumed=new HashSet<String>();
        for(var list:input.at("/context/lists")) {
            var ids=new ArrayList<String>();list.path("sourceIds").forEach(x->ids.add(x.asText()));
            if(ids.isEmpty()||!byId.keySet().containsAll(ids)||ids.stream().anyMatch(consumed::contains))continue;
            var order=new ArrayList<>(byId.keySet());int start=order.indexOf(ids.get(0));
            if(start<0||start+ids.size()>order.size()||!order.subList(start,start+ids.size()).equals(ids))continue;
            String intro=list.path("precedingSourceId").asText();boolean attach=start>0&&order.get(start-1).equals(intro)&&!consumed.contains(intro);
            var group=new LinkedHashMap<String,Object>();group.put("kind","list");group.put("listId",list.path("id").asText());
            if(attach)group.put("precedingParagraph",byId.get(intro));
            group.put("items",ids.stream().map(byId::get).toList());
            replacements.put(attach?intro:ids.get(0),group);consumed.addAll(ids);if(attach)consumed.add(intro);
        }
        var result=new ArrayList<Object>();for(var p:passages) {
            if(replacements.containsKey(p.id()))result.add(replacements.get(p.id()));else if(!consumed.contains(p.id()))result.add(p);
        }
        return result;
    }
    private static Object source(JsonNode input,Passage passage) {
        if(!input.path("inlineStructure").asBoolean())return passage;
        var data=new LinkedHashMap<String,Object>();data.put("id",passage.id());data.put("selector",passage.selector());data.put("text",passage.text());
        for(var list:input.at("/context/lists")) {
            for(var id:list.path("sourceIds"))if(id.asText().equals(passage.id())) {
                data.put("listId",list.path("id").asText());data.put("kind","list_item");
            }
            if(list.path("precedingSourceId").asText().equals(passage.id()))data.put("followingListId",list.path("id").asText());
        }
        return data;
    }
    static Map<String,Object> schema(JsonNode input,List<Passage> passages) {
        var properties=new LinkedHashMap<String,Object>();
        for(var range:ranges(input,passages)) properties.put(range.id(),Map.of("type","object","properties",Map.of(
            "title",Map.of("type","string"),"explanation",Map.of("type","string")),
            "required",List.of("title","explanation"),"additionalProperties",false));
        return Map.of("type","object","properties",properties,"required",new ArrayList<>(properties.keySet()),"additionalProperties",false);
    }
    static List<ReadingUnitContract.Unit> validate(JsonNode output,JsonNode input,List<Passage> passages) {
        var ranges=ranges(input,passages);var drafts=new ArrayList<ReadingUnitContract.Draft>();
        if(!output.isObject()||output.size()!=ranges.size()) throw new ReaderValidationFailure("UNIT_COVERAGE","/readingUnits");
        for(var range:ranges) {
            var unit=output.path(range.id());
            drafts.add(new ReadingUnitContract.Draft(range.sourceIds(),unit.path("title").asText(),unit.path("explanation").asText()));
        }
        return ReadingUnitContract.validate(drafts,passages);
    }
}
