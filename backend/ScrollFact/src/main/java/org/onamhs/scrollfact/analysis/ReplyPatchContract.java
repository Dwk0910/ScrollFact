package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import java.util.*;

/** Model supplies patches, never the final comment. Offsets are Java/JS UTF-16. */
final class ReplyPatchContract {
    static final int VERSION=2;
    static final Set<String> STATUSES=Set.of("suggestions_available","no_issue","no_useful_edit","request_already_satisfied");
    static final Set<String> LOGIC=Set.of("근거 없는 인과관계","논리적 비약","근거 없는 일반화","의도 추측");
    static Map<String,Object> schema() {
        var string=Map.of("type","string");
        var finding=new LinkedHashMap<String,Object>();
        for(String k:List.of("id","issue","draftQuote","reason","sourceId","quote"))finding.put(k,string);
        finding.put("evidenceKind",Map.of("type","string","enum",List.of("source","logic","user_request")));
        var edit=new LinkedHashMap<>(finding);
        edit.put("operation",Map.of("type","string","enum",List.of("insert","replace","delete")));edit.put("replacement",string);
        edit.put("placement",Map.of("type","string","enum",List.of("before","after","")));
        return object(Map.of("schemaVersion",Map.of("type","integer","enum",List.of(VERSION)),
            "needed",Map.of("type","boolean"),"status",Map.of("type","string","enum",STATUSES.stream().sorted().toList()),
            "reason",string,"edits",Map.of("type","array","items",object(edit)),"findings",Map.of("type","array","items",object(finding))));
    }
    private static Map<String,Object> object(Map<String,Object> props){return Map.of("type","object","properties",props,"required",new ArrayList<>(props.keySet()),"additionalProperties",false);}
    private static ApiFailure invalid(String field){return new ApiFailure(502,"reply_guard_patch_"+field,"답글 수정안의 구조를 확인하지 못했습니다 ("+field+").");}
    private static boolean text(JsonNode n,String k,int max){return n.path(k).isTextual()&&!n.path(k).asText().isBlank()&&n.path(k).asText().length()<=max;}
    private static void require(boolean ok,String field){if(!ok)throw invalid(field);}

    /** Format-only migration for approved examples and an older provider response. */
    static ObjectNode fromLegacy(JsonNode legacy,JsonNode input) {
        var out=JsonNodeFactory.instance.objectNode().put("schemaVersion",VERSION).put("needed",legacy.path("needed").asBoolean())
            .put("status",legacy.path("needed").asBoolean()?"suggestions_available":ReplyGuardController.explicitEdit(input)?"request_already_satisfied":"no_issue")
            .put("reason",legacy.path("reason").asText());
        var edits=out.putArray("edits");out.putArray("findings");
        if(legacy.has("basis"))out.set("basis",legacy.get("basis"));
        if(!legacy.path("needed").asBoolean())return out;
        String span=legacy.path("draftQuote").asText(),replacement=legacy.path("replacement").asText();
        boolean wording=legacy.path("issue").asText().equals("표현 다듬기")&&ReplyGuardController.explicitEdit(input);
        if(wording){
            String draft=input.path("draft").asText(),after=legacy.path("text").asText();
            // Preserve the approved answer exactly; choose one minimal surrounding span.
            int start=0,end=draft.length(),tail=after.length();
            while(start<end&&start<tail&&draft.charAt(start)==after.charAt(start))start++;
            if(start>0&&start<end&&Character.isLowSurrogate(draft.charAt(start)))start--;
            while(end>start&&tail>start&&draft.charAt(end-1)==after.charAt(tail-1)){end--;tail--;}
            if(start==end){span=draft;replacement=after;}else{span=draft.substring(start,end);replacement=after.substring(start,tail);}
        }
        var e=edits.addObject().put("id","e1").put("operation",replacement.isEmpty()?"delete":"replace")
            .put("draftQuote",span).put("replacement",replacement).put("placement","").put("evidenceKind",wording?"user_request":"source");
        for(String k:List.of("issue","reason","sourceId","quote"))e.put(k,legacy.path(k).asText());
        return out;
    }
    static ObjectNode validateAndAssemble(JsonNode raw,JsonNode input) {
        require(raw!=null&&raw.isObject()&&raw.path("needed").isBoolean(),"shape");
        ObjectNode out=raw.has("schemaVersion")?(ObjectNode)raw.deepCopy():fromLegacy(raw,input);
        require(out.path("schemaVersion").isInt()&&out.path("schemaVersion").asInt()==VERSION,"version");
        require(out.path("needed").isBoolean()&&STATUSES.contains(out.path("status").asText())&&text(out,"reason",240),"status");
        require(out.path("edits").isArray()&&out.path("edits").size()<=8&&out.path("findings").isArray()&&out.path("findings").size()<=8,"arrays");
        String draft=input.path("draft").asText();var ids=new HashSet<String>();var edits=new ArrayList<ObjectNode>();
        for(var item:out.path("edits")) {
            validateItem(item,input,ids);require(item.path("operation").isTextual()&&Set.of("insert","replace","delete").contains(item.path("operation").asText()),"operation");
            if(input.path("deletionOnly").asBoolean(false))require(item.path("operation").asText().equals("delete"),"deletion_only");
            require(item.path("replacement").isTextual()&&item.path("replacement").asText().length()<=4000,"replacement");
            String quote=item.path("draftQuote").asText(),replacement=item.path("replacement").asText();
            require(item.path("operation").asText().equals("delete")?replacement.isEmpty():!replacement.isBlank(),"delete");
            boolean insert=item.path("operation").asText().equals("insert");
            // Missing context is an addition/removal problem, not permission to replace
            // the author's words with an article summary. Tabs alone do not opt into rewriting.
            if(input.path("userRequest").asText().isBlank()&&item.path("issue").asText().equals("조건 누락"))
                require(!item.path("operation").asText().equals("replace")&&(!insert||replacement.length()<=120),"condition_composition");
            require(insert||!quote.equals(replacement),"unchanged_patch");
            if(input.path("userRequest").asText().isBlank()&&item.path("operation").asText().equals("replace")) {
                // Even a changed issue label cannot license replacing correct sentences.
                for(String sentence:quote.split("(?<=[.!?。！？])\\s*"))
                    require(sentence.strip().length()<4 || !replacement.contains(sentence.strip()),"unchanged_sentence_in_replace");
            }
            int start=draft.indexOf(quote);require(start==draft.lastIndexOf(quote),"ambiguous_span");
            if(insert){require(Set.of("before","after").contains(item.path("placement").asText()),"placement");if(item.path("placement").asText().equals("after"))start+=quote.length();}
            else require(item.path("placement").asText("").isEmpty(),"placement");
            if(!insert&&!replacement.isEmpty())require(!ReplyStanceGuard.reverses(quote,replacement),"stance_reversal");
            var e=(ObjectNode)item;e.put("start",start);e.put("end",insert?start:start+quote.length());edits.add(e);
        }
        for(var finding:out.path("findings"))validateItem(finding,input,ids);
        edits.sort(Comparator.comparingInt(e->e.path("start").asInt()));int last=0;
        int previousStart=-1;
        for(var e:edits){require(e.path("start").asInt()>=last&&e.path("start").asInt()!=previousStart,"overlap");previousStart=e.path("start").asInt();last=e.path("end").asInt();}
        String status=out.path("status").asText();boolean hasEdits=!edits.isEmpty(),hasFindings=!out.path("findings").isEmpty();
        require(out.path("needed").asBoolean()==hasEdits,"needed");
        require(switch(status){case "suggestions_available"->hasEdits;case "no_useful_edit"->!hasEdits&&hasFindings;case "no_issue"->!hasEdits&&!hasFindings;case "request_already_satisfied"->!hasEdits&&!hasFindings&&ReplyGuardController.explicitEdit(input);default->false;},"status_consistency");
        var text=new StringBuilder(draft);
        for(int i=edits.size()-1;i>=0;i--){var e=edits.get(i);text.replace(e.path("start").asInt(),e.path("end").asInt(),e.path("replacement").asText());}
        require(text.length()<=4000,"length");
        if(hasEdits)require(!ReplyStanceGuard.dropsDemand(draft,text.toString()),"demand_removed");
        if(hasEdits&&!text.toString().codePoints().anyMatch(Character::isLetterOrDigit)) {
            // Deleting an entire comment is not an applicable suggestion. Keep the finding.
            var findings=(ArrayNode)out.path("findings");
            for(var e:edits){var f=e.deepCopy();for(String k:List.of("operation","replacement","start","end"))f.remove(k);findings.add(f);}
            out.putArray("edits");out.put("needed",false).put("status","no_useful_edit");text=new StringBuilder(draft);
        } else require(!hasEdits||!text.toString().equals(draft),"unchanged_result");
        // All patches form one atomic suggestion in v2. No unsafe independent selection.
        out.put("applicationMode","atomic").put("text",text.toString());
        var first=out.path("edits").isEmpty()?null:out.path("edits").get(0);
        for(String k:List.of("issue","draftQuote","sourceId","quote","replacement"))out.put(k,first==null?"":first.path(k).asText());
        return out;
    }
    private static void validateItem(JsonNode item,JsonNode input,Set<String> ids) {
        require(item.isObject()&&text(item,"id",80)&&ids.add(item.path("id").asText())&&text(item,"reason",240),"item");
        require(ReplyGuardController.ISSUES.contains(item.path("issue").asText()),"issue");
        require(text(item,"draftQuote",4000)&&input.path("draft").asText().contains(item.path("draftQuote").asText()),"draft_quote");
        String kind=item.path("evidenceKind").asText(),issue=item.path("issue").asText();
        require(!issue.equals("표현 다듬기")||ReplyGuardController.explicitEdit(input),"unsolicited_rewrite");
        require(item.path("sourceId").isTextual()&&item.path("quote").isTextual(),"source_fields");
        if(kind.equals("source")) {
            JsonNode source=null;for(var s:input.path("sources"))if(s.path("id").asText().equals(item.path("sourceId").asText()))source=s;
            require(source!=null&&text(item,"quote",400)&&source.path("text").asText().contains(item.path("quote").asText()),"source_quote");
        } else {
            require(kind.equals("logic")?LOGIC.contains(issue):kind.equals("user_request")&&ReplyGuardController.explicitEdit(input)&&issue.equals("표현 다듬기"),"evidence_kind");
            require(item.path("sourceId").asText().isEmpty()&&item.path("quote").asText().isEmpty(),"invented_source");
        }
    }
    static ObjectNode incomplete(String reason,String basis,JsonNode input) {
        var out=JsonNodeFactory.instance.objectNode().put("schemaVersion",VERSION).put("needed",false).put("status","review_incomplete")
            .put("reason",reason).put("basis",basis).put("applicationMode","atomic").put("text",input.path("draft").asText());
        out.putArray("edits");out.putArray("findings");return out;
    }
}
