package org.onamhs.scrollfact.analysis;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.jsoup.nodes.Element;

/** Retain explicitly referenced notes, never an entire site footer. No DOM mutation. */
final class ReferencedFooterNotes {
    static List<Element> find(Element footer) {
        var region=footer.parent()==null?null:footer.parent().closest("main,[role=main],article,[itemprop~=articleBody]");
        if(region==null||CommentExtractor.hidden(footer))return List.of();
        var document=footer.ownerDocument();if(document==null)return List.of();
        var ids=new HashMap<String,List<Element>>();
        for(var e:document.select("[id]"))ids.computeIfAbsent(e.id(),k->new ArrayList<>()).add(e);
        var found=Collections.newSetFromMap(new IdentityHashMap<Element,Boolean>());
        for(var link:region.select("a[href]")) {
            if(link.closest("footer,nav,header,aside,form")!=null||CommentExtractor.hidden(link)||CommentExtractor.inside(link))continue;
            String id=fragment(link.attr("href"));var matches=ids.getOrDefault(id,List.of());
            if(matches.size()!=1)continue;
            var note=matches.get(0);
            if(note==footer||!note.parents().contains(footer)||CommentExtractor.hidden(note)||CommentExtractor.inside(note))continue;
            if(!Set.of("article","section","div","li","p","dd").contains(note.normalName()))continue;
            if(note.closest("nav,aside,form")!=null)continue;
            boolean explicit=link.attr("role").equals("doc-noteref")||note.attr("role").equals("doc-footnote")||note.attr("role").equals("doc-endnote");
            boolean reciprocal=false;
            if(!link.id().isBlank()&&ids.getOrDefault(link.id(),List.of()).size()==1)
                for(var back:note.select("a[href]"))if(!CommentExtractor.hidden(back)&&fragment(back.attr("href")).equals(link.id()))reciprocal=true;
            if(explicit||reciprocal)found.add(note);
        }
        // DOM order, and only the outer retained note if targets are nested.
        var ordered=new ArrayList<Element>();for(var e:footer.getAllElements())if(found.contains(e))ordered.add(e);
        ordered.removeIf(e->e.parents().stream().anyMatch(found::contains));
        return List.copyOf(ordered);
    }
    private static String fragment(String href) {
        if(!href.startsWith("#")||href.length()<2)return "";
        try{return URLDecoder.decode(href.substring(1).replace("+","%2B"),StandardCharsets.UTF_8);}catch(IllegalArgumentException invalid){return "";}
    }
}
