package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Semantic markup first, then explicit widget adapters. Never infer a comment from page-wide prose. */
final class CommentExtractor {
    static final String ROOTS = "[itemtype$=/Answer], [itemtype$=/Comment], [itemprop=comment], [data-comment-id], .comment, .comment-item, .u_cbox_comment";
    static final String AREAS = "[itemprop=comment], [data-comments], #comments, .comments, .comment-list, .u_cbox, [itemtype$=/Comment]";
    static boolean inside(Element element) { return element.closest(ROOTS + "," + AREAS) != null; }
    static boolean hidden(Element element) {
        for (Element e = element; e != null; e = e.parent()) {
            String style = e.attr("style").replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
            if (e.hasAttr("hidden") || e.attr("aria-hidden").equals("true") || style.contains("display:none") || style.contains("visibility:hidden") || e.closest("form,[contenteditable]:not([contenteditable=false]),[data-scrollfact-root]") != null) return true;
        }
        return false;
    }
    static List<Passage> extract(Element document) {return extract(document,null);}
    static boolean outsidePrimary(Element element,Element primary) {
        return inside(element) && (primary==null || element.closest(ROOTS)!=primary.closest(ROOTS));
    }
    static List<Passage> extract(Element document,Element primary) {
        var result = new ArrayList<Passage>();
        var seen = Collections.newSetFromMap(new IdentityHashMap<Element, Boolean>());
        var emittedBodies = Collections.newSetFromMap(new IdentityHashMap<Element, Boolean>());
        int characters = 0;
        for (Element root : document.select(ROOTS)) {
            if (hidden(root) || root.closest("blockquote,q") != null || (primary!=null&&root==primary.closest(ROOTS))) continue;
            for (Element body : root.select("[itemprop=text], [data-comment-body], .comment-body, .comment-content, .u_cbox_contents")) {
                // Nested replies belong to their own comment, not their ancestor's text.
                if (body.closest(ROOTS) != root || hidden(body) || !seen.add(body)) continue;
                // Several body selectors may describe nested wrappers of the same comment.
                // The outer extracted body already contains this text (including quotations).
                // Stop at the owning root so an independently authored reply remains separate.
                if (coveredByBody(body, root, emittedBodies)) continue;
                var clean = body.clone(); clean.select("script,style,form,button,[hidden],[aria-hidden=true],[contenteditable]:not([contenteditable=false])").remove();
                // Keep quoted words as context, but exclude independently authored replies.
                clean.select(ROOTS).stream()
                        .filter(e -> e != clean && e.closest("blockquote,q") == null)
                        .toList().forEach(Element::remove);
                clean.getAllElements().stream().filter(CommentExtractor::hidden).toList().forEach(Element::remove);
                String text = text(clean);
                if (text.isBlank()) continue;
                characters += text.length();
                if (result.size() >= 200 || characters > 100_000) throw new ApiFailure(422, "comments_too_large", "화면에 불러온 댓글이 200개 또는 10만 자를 넘었습니다. 댓글 처리 범위를 확인해 주세요.");
                result.add(new Passage("comment-" + (result.size() + 1), HtmlParser.selector(body), text));
                emittedBodies.add(body);
            }
        }
        return List.copyOf(result);
    }

    private static boolean coveredByBody(Element body, Element root, Set<Element> emittedBodies) {
        for (Element ancestor = body.parent(); ancestor != null && ancestor.closest(ROOTS) == root; ancestor = ancestor.parent()) {
            if (emittedBodies.contains(ancestor)) return true;
            if (ancestor == root) break;
        }
        return false;
    }

    /** Preserve authored HTML boundaries without creating extra comments or changing selectors. */
    static String text(Element element) {
        var value = new StringBuilder();
        var parts = new ArrayList<TextPart>();
        appendText(element, value, true, parts);
        parts.add(new TextPart(value.toString(), false));
        var result = new StringBuilder();
        for (int i=0;i<parts.size();i++) {
            var part=parts.get(i);
            String text=part.text();
            if (!part.literal()) {
                text=text.replaceAll("[ \\t]+", " ").replaceAll("[ \\t]*\\n[ \\t]*", "\n")
                    .replaceAll("\\n{3,}", "\n\n");
                if(i==0)text=text.stripLeading();
                if(i==parts.size()-1)text=text.stripTrailing();
            }
            result.append(text);
        }
        return result.toString();
    }
    private record TextPart(String text, boolean literal) {}

    private static void appendText(Node node, StringBuilder value, boolean root, List<TextPart> parts) {
        if (node instanceof TextNode text) {
            value.append(text.getWholeText().replaceAll("[\\s\\u00a0]+", " "));
        } else if (node instanceof Element element) {
            if (element.normalName().equals("pre")) {
                value.append('\n');
                parts.add(new TextPart(value.toString(), false));
                value.setLength(0);
                var literal=new StringBuilder();
                appendLiteral(element,literal);
                parts.add(new TextPart(literal.toString().replace("\r\n","\n").replace('\r','\n'), true));
                value.append('\n');
                return;
            }
            if (element.normalName().equals("br")) { value.append('\n'); return; }
            // XML-serialized browser snapshots do not carry Jsoup's HTML block-tag metadata.
            boolean boundary = !root && HtmlParser.BLOCKS.contains(element.normalName());
            if (boundary) value.append('\n');
            for (Node child : element.childNodes()) appendText(child, value, false, parts);
            if (boundary) value.append('\n');
        }
    }
    private static void appendLiteral(Node node, StringBuilder value) {
        if(node instanceof TextNode text)value.append(text.getWholeText());
        else if(node instanceof Element element && element.normalName().equals("br"))value.append('\n');
        else for(Node child:node.childNodes())appendLiteral(child,value);
    }
}
