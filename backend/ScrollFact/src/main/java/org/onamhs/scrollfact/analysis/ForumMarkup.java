package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.jsoup.nodes.*;

/** Vanilla's explicit post/header/message hierarchy, independent of host name.
 * Only annotate existing elements: selectors must still resolve in the unmodified browser DOM. */
final class ForumMarkup {
    static Element prepare(Document document) {
        var primary=new ArrayList<Element>();
        for(var item:document.select(".ItemDiscussion[id^=Discussion_], .ItemComment[id^=Comment_]")) {
            if(CommentExtractor.hidden(item)||item.closest("blockquote,q")!=null)continue;
            boolean discussion=item.hasClass("ItemDiscussion");
            String ownerClass=discussion?"Discussion":"Comment";
            var owners=item.children().stream().filter(e->e.hasClass(ownerClass)).toList();
            if(owners.size()!=1)continue;
            var owner=owners.get(0);
            var headers=owner.children().stream().filter(e->e.hasClass(discussion?"DiscussionHeader":"CommentHeader")).toList();
            var bodies=new ArrayList<Element>();
            for(var wrap:owner.children())if(wrap.hasClass("Item-BodyWrap"))
                for(var body:wrap.children())if(body.hasClass("Item-Body"))
                    for(var message:body.children())if(message.hasClass("Message")&&!CommentExtractor.hidden(message))bodies.add(message);
            if(headers.size()!=1||bodies.size()!=1)continue;
            var message=bodies.get(0);
            owner.attr("data-comment-id",item.id());
            message.attr("data-comment-body","");
            for(var author:headers.get(0).select(".AuthorWrap > .Author > a.Username[href]"))
                if(!CommentExtractor.hidden(author)&&author.closest("blockquote,q")==null)
                    author.attr("data-comment-author",author.text());
            if(discussion)primary.add(message);
        }
        // A feed with several discussions has no uniquely identified main post.
        return primary.size()==1?primary.get(0):null;
    }
}
