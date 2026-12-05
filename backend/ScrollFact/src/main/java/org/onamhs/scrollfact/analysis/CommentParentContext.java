package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.jsoup.nodes.Element;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** DOM nesting only: not proof of agreement, reply intent, or speaker identity. */
final class CommentParentContext {
    private CommentParentContext() {}
    static Map<String,String> extract(Element document,List<Passage> comments) {
        var roots=new IdentityHashMap<Element,String>();
        for(var comment:comments) {
            var body=document.selectFirst(comment.selector());
            if(body==null||CommentExtractor.hidden(body)||body.closest("blockquote,q")!=null)continue;
            var root=body.closest(CommentExtractor.ROOTS);
            if(root!=null)roots.put(root,comment.id());
        }
        var result=new LinkedHashMap<String,String>();
        for(var comment:comments) {
            var body=document.selectFirst(comment.selector());
            if(body==null)continue;
            var root=body.closest(CommentExtractor.ROOTS);
            if(root==null||!roots.containsKey(root)||root.parent()==null)continue;
            var parent=root.parent().closest(CommentExtractor.ROOTS);
            // Never skip an unextracted parent and silently attach to a grandparent.
            var parentId=roots.get(parent);
            if(parentId!=null&&!parentId.equals(comment.id()))result.put(comment.id(),parentId);
        }
        return Map.copyOf(result);
    }
}
