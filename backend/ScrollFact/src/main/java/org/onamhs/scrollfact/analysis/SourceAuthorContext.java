package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Explicit local bylines/microdata only. Authors identify a source, not speakers inside quotes. */
final class SourceAuthorContext {
    private static final String SCOPES=CommentExtractor.ROOTS+",[itemtype$=/Question],article,[itemtype$=/Article],[itemtype$=/NewsArticle],[itemtype$=/BlogPosting]";
    private static final String AUTHORS="[itemprop~=(^|\\s)author(\\s|$)],[rel~=(?i)(^|\\s)author(\\s|$)],[data-comment-author]";
    static Map<String,String> extract(Element document,List<Passage> body,List<Passage> comments) {
        var result=new LinkedHashMap<String,String>();
        var passages=new ArrayList<>(body);passages.addAll(comments);
        for(var passage:passages) {
            var element=document.selectFirst(passage.selector().split("::sf-paragraph\\(",2)[0]);
            if(element==null||CommentExtractor.hidden(element))continue;
            var root=element.closest(SCOPES);
            if(root==null)continue;
            var names=new LinkedHashSet<String>();
            for(var author:root.select(AUTHORS)) {
                if(author.closest(SCOPES)!=root||author.closest("blockquote,q,aside,nav")!=null||CommentExtractor.hidden(author)||embeddedOwner(author,root))continue;
                String name=author.attr("data-comment-author").trim();
                if(name.isEmpty()) {
                    var named=author.select("[itemprop~=(^|\\s)name(\\s|$)]");
                    if(!named.isEmpty()) {
                        for(var node:named)if(!CommentExtractor.hidden(node)&&node.closest("blockquote,q")==null) {
                            String value=visibleName(node);if(!value.isBlank())names.add(value);
                        }
                        continue;
                    }
                    name=visibleName(author);
                }
                if(!name.isBlank())names.add(name);
            }
            // Do not select one person from an ambiguous multi-author source.
            if(names.size()==1)result.put(passage.id(),names.iterator().next());
        }
        return Collections.unmodifiableMap(result);
    }
    private static boolean embeddedOwner(Element author,Element root) {
        // The author element itself may be a Person itemscope. Its parent owns the author property.
        for(Element parent=author.parent();parent!=null&&parent!=root;parent=parent.parent())
            if(parent.hasAttr("itemscope")||parent.hasAttr("itemtype"))return true;
        return false;
    }
    private static String visibleName(Element element) {
        // HTML microdata encodes a meta property's value in content, not descendant text.
        // Callers already enforce local ownership and exclude hidden/quoted bylines.
        if(element.normalName().equals("meta"))return element.attr("content").trim();
        var clean=element.clone();
        clean.select("script,style,form,button,blockquote,q,[hidden],[aria-hidden=true]").remove();
        clean.getAllElements().stream().filter(CommentExtractor::hidden).toList().forEach(Element::remove);
        return clean.text().trim();
    }
}
