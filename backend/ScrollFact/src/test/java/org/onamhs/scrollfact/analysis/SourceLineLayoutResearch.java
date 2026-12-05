package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import java.util.regex.Pattern;

/** Physical-line hints, not a Markdown AST or semantic field parser. Original text stays authoritative. */
final class SourceLineLayoutResearch {
    private static final Pattern FENCE=Pattern.compile("^ {0,3}(`{3,}|~{3,})(.*)$");
    static JsonNode input(JsonNode input,ObjectMapper mapper,boolean enabled) {
        ObjectNode clean=(ObjectNode)SourceFidelityResearch.input(input,mapper);
        if(!enabled)return clean;
        var layout=clean.putObject("sourceLineLayout");
        layout.put("meaning","physical_lines_not_semantic_relations");
        var sources=layout.putObject("sources");
        for(var p:clean.path("passages"))sources.set(p.path("id").asText(),mapper.valueToTree(lines(p.path("text").asText())));
        return clean;
    }
    static List<Map<String,Object>> lines(String text) {
        var rows=new ArrayList<Map<String,Object>>();int start=0;char fence=0;int fenceWidth=0;
        while(start<text.length()) {
            int end=start;while(end<text.length()&&text.charAt(end)!='\r'&&text.charAt(end)!='\n')end++;
            String body=text.substring(start,end);int finish=end;
            if(finish<text.length()){char eol=text.charAt(finish++);if(eol=='\r'&&finish<text.length()&&text.charAt(finish)=='\n')finish++;}
            var match=FENCE.matcher(body);String kind;
            if(fence!=0) {
                boolean closes=match.matches()&&match.group(1).charAt(0)==fence&&match.group(1).length()>=fenceWidth&&match.group(2).isBlank();
                kind=closes?"fence_end":"code";if(closes){fence=0;fenceWidth=0;}
            } else if(match.matches()&&!(match.group(1).charAt(0)=='`'&&match.group(2).contains("`"))) {
                kind="fence_start";fence=match.group(1).charAt(0);fenceWidth=match.group(1).length();
            } else if(body.isBlank())kind="blank";
            else if(body.matches("^ {0,3}#{1,6}\\s+.*"))kind="heading_marker";
            else if(body.matches("^\\s*(?:[-+*]|[0-9]+[.)])\\s+.*"))kind="list_marker";
            else kind="text";
            var row=new LinkedHashMap<String,Object>();row.put("line",rows.size()+1);row.put("startUtf16",start);row.put("endUtf16",finish);
            row.put("raw",text.substring(start,finish));row.put("marker",kind);rows.add(row);start=finish;
        }
        return rows;
    }
}
