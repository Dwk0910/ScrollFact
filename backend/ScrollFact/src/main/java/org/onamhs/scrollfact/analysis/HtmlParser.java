package org.onamhs.scrollfact.analysis;

import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import java.util.*;
import java.net.URI;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.nodes.Node;
import org.jsoup.nodes.TextNode;
import org.jsoup.parser.Parser;
import org.springframework.stereotype.Component;

@Component
public class HtmlParser {
    private static final Set<String> EXCLUDED = Set.of("script", "style", "noscript", "nav", "header", "footer", "aside", "iframe", "form");
    public ParsedPage parse(String html, String url) {
        return parse(html, url, true);
    }
    /** Original-content reading keeps links as references without scheduling external verification. */
    public ParsedPage parseOriginal(String html, String url) {
        return parse(html, url, false);
    }
    private ParsedPage parse(String html, String url, boolean externalVerification) {
        // XML serialization preserves the browser DOM, even if scripts inserted a div inside p.
        var document = html.startsWith("<!--scrollfact-dom-v1-->")
            ? Jsoup.parse(html, url, Parser.xmlParser()) : Jsoup.parse(html, url);
        var forumPrimary = ForumMarkup.prepare(document);
        var primary = StructuredContentRoot.find(document);
        if (primary == null) primary = forumPrimary;
        var scope = primary != null ? primary : contentRoot(document);
        var passages = new ArrayList<Passage>();
        var links = new LinkedHashSet<String>();
        var headingContext = new LinkedHashMap<String,List<String>>();
        var elementPassageIds = new IdentityHashMap<Element,String>();
        var listPassageIds = new LinkedHashMap<Element,List<String>>();
        var listItemSources = new LinkedHashMap<Element,LinkedHashMap<Element,List<String>>>();
        var tableSources = new LinkedHashMap<Element,List<String>>();
        var cellSources = new IdentityHashMap<Element,List<String>>();
        int characters = 0;
        // Original source units include individual list items and table cells.
        // Preserve them separately for exact anchors; do not merge them to fit a prose-paragraph limit.
        int sourceUnitLimit=externalVerification?200:1000;
        // Traverse direct prose as well as p/li: many publishers use article + br.
        var segments = new ArrayList<Segment>();
        collect(scope, segments,new TreeMap<>(),primary);
        for (var segment : segments) {
            String text = segment.text();
            if (text.isEmpty() || isContactSignature(text)) continue;
            characters += text.length();
            if (passages.size() >= sourceUnitLimit || characters > 200_000)
                throw new ApiFailure(422, "document_too_complex", "선택한 본문 영역이 원문 구간 "+sourceUnitLimit+"개 또는 20만 자를 초과했습니다. 목록 항목과 표의 칸도 개별 구간으로 계산합니다. 원문을 일부만 분석하지 않습니다.");
            passages.add(new Passage("section-" + (passages.size() + 1), segment.selector(), text));
            String passageId=passages.get(passages.size()-1).id();
            if(!segment.headings().isEmpty()) headingContext.put(passageId,segment.headings());
            elementPassageIds.put(segment.element(),passageId);
            Element table=segment.element().closest("table");
            if(table!=null)tableSources.computeIfAbsent(table,k->new ArrayList<>()).add(passageId);
            Element cell=segment.element().closest("td,th");
            if(cell!=null)cellSources.computeIfAbsent(cell,k->new ArrayList<>()).add(passageId);
            Element list=segment.element().closest("ul,ol");
            if(list!=null) {
                listPassageIds.computeIfAbsent(list,k->new ArrayList<>()).add(passageId);
                Element item=segment.element().closest("li");
                // Preserve authored item boundaries without importing nested-list text.
                if(item!=null&&item.parent()==list)listItemSources.computeIfAbsent(list,k->new LinkedHashMap<>())
                    .computeIfAbsent(item,k->new ArrayList<>()).add(passageId);
            }
            for (var link : segment.links()) {
                try {
                    URI uri = URI.create(link).normalize();
                    if (!Set.of("http", "https").contains(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) continue;
                    String canonical = uri.getScheme().toLowerCase() + "://" + uri.getHost().toLowerCase()
                        + (uri.getPort() == -1 ? "" : ":" + uri.getPort())
                        + (uri.getRawPath().isEmpty() ? "/" : uri.getRawPath())
                        + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                    if (!canonical.equals(url.split("#", 2)[0])) links.add(canonical);
                } catch (IllegalArgumentException ignored) { }
            }
        }
        if (passages.isEmpty()) throw new ApiFailure(422, "no_passages", "분석할 문단을 찾지 못했습니다.");
        if (externalVerification && links.size() > 40) throw new ApiFailure(422, "too_many_sources", "본문에 연결된 출처가 40개를 초과했습니다. 출처 처리 범위 확장이 필요합니다.");
        var comments = CommentExtractor.extract(document,primary);
        var images = new ArrayList<ImageMaterial>();
        for (Element img : scope.select("img")) {
            if (excluded(img) || CommentExtractor.outsidePrimary(img,primary) || CommentExtractor.hidden(img) || decorativeImage(img)) continue;
            String imageUrl = img.absUrl("data-scrollfact-image-src");
            if (imageUrl.isBlank()) imageUrl = img.absUrl("data-src");
            if (imageUrl.isBlank()) imageUrl = img.absUrl("src");
            if (!imageUrl.startsWith("https://") && !imageUrl.startsWith("http://")) continue;
            if (img.attr("role").equals("presentation")) continue;
            String caption = img.attr("alt").trim();
            Element figure = img.closest("figure");
            if (figure != null && figure.selectFirst("figcaption") != null) caption = figure.selectFirst("figcaption").text();
            // This is source discovery, not a provider request. Preserve every image
            // reference; AnalysisService accounts for retrieval/byte failures per image.
            images.add(new ImageMaterial("image-" + (images.size()+1), selector(img), imageUrl, caption));
        }
        String publishedAt=PublicationContext.extract(document);
        var lists=new ArrayList<SourceList>();
        var listIds=new IdentityHashMap<Element,String>();
        listPassageIds.keySet().forEach(list -> listIds.put(list,"list-"+(listIds.size()+1)));
        listPassageIds.forEach((list,ids)->lists.add(new SourceList(listIds.get(list),list.normalName(),ids,
            elementPassageIds.getOrDefault(list.previousElementSibling(),""),
            list.parent()==null?"":listIds.getOrDefault(list.parent().closest("ul,ol"),""),
            new ArrayList<>(listItemSources.getOrDefault(list,new LinkedHashMap<>()).values()))));
        return new ParsedPage(List.copyOf(passages), List.copyOf(links), comments, !document.select(CommentExtractor.AREAS).isEmpty() || !comments.isEmpty(), List.copyOf(images),new DocumentContext(publishedAt,headingContext,lists,QuotedTextContext.extract(document,passages,comments),SourceAuthorContext.extract(document,passages,comments),CommentParentContext.extract(document,comments),TableContext.extract(tableSources,cellSources),SourceMarkupContext.extract(document,passages,comments),SourceReferenceContext.extract(document,passages,comments),DefinitionListContext.extract(document,passages,comments)));
    }
    private boolean decorativeImage(Element image) {
        if ("true".equals(image.attr("data-scrollfact-image-decorative"))) return true;
        for (Element e = image; e != null; e = e.parent()) {
            if (e.normalName().equals("button") || Set.of("button", "menu", "menubar", "navigation", "banner").contains(e.attr("role")) || e.hasAttr("data-ad-slot")) return true;
            for (String token : e.classNames())
                if (token.matches("(?i)(?:ad|ads|advertisement|advert|ad[-_].*)")) return true;
        }
        return false;
    }
    // Only a standalone email or a short reporter signature is unambiguously
    // contact metadata. A sentence mentioning an email must remain in the article.
    static boolean isContactSignature(String text) {
        return text.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
            || text.matches("[가-힣A-Za-z· .-]{1,40} 기자\\s+[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    }

    // Shared block/inline boundary rules with content/sourceSegments.ts. No host-specific selectors.
    static final Set<String> BLOCKS = Set.of("address", "article", "aside", "blockquote", "div", "dl", "dt", "dd", "fieldset", "figcaption", "figure", "footer", "form", "h1", "h2", "h3", "h4", "h5", "h6", "header", "hr", "li", "main", "nav", "ol", "p", "pre", "section", "table", "tbody", "thead", "tr", "td", "th", "ul");
    private record Segment(String selector, String text, List<String> links, List<String> headings,Element element) { }
    private static String normalized(String text) { return text.replaceAll("[\\s\\u00a0]+", " ").trim(); }
    private static boolean svgMetadata(Element element) {
        return Set.of("title", "desc", "metadata").contains(element.normalName())
            && element.closest("svg") != null;
    }
    private boolean omit(Element e,Element primary,Element retainedNote) {
        // Visible figure captions can carry conditions essential to the author's argument.
        // Traverse authored text; image pixels/alt attributes remain in the image channel.
        return excluded(e,retainedNote) || CommentExtractor.hidden(e) || CommentExtractor.outsidePrimary(e,primary) || Set.of("h1", "h2", "h3", "h4", "h5", "h6", "button", "textarea", "select").contains(e.normalName())
            || (e.hasAttr("contenteditable") && !e.attr("contenteditable").equals("false"))
            || (Set.of("span", "a").contains(e.normalName()) && !e.select("img").isEmpty());
    }
    private void collect(Element element, List<Segment> output) {
        collect(element,output,new TreeMap<>(),null);
    }
    private void collect(Element element,List<Segment> output,TreeMap<Integer,String> headings,Element primary) {
        collect(element,output,headings,primary,null);
    }
    private void collect(Element element,List<Segment> output,TreeMap<Integer,String> headings,Element primary,Element retainedNote) {
        if (svgMetadata(element)) return;
        if(element.normalName().equals("footer")&&retainedNote==null) {
            if(!excluded(element.parent()))for(var note:ReferencedFooterNotes.find(element))
                collect(note,output,new TreeMap<>(headings),primary,note);
            return;
        }
        // A section or quotation inherits its enclosing context, but headings inside it
        // must not relabel the next independent section or the author's following prose.
        // Plain div wrappers do not create such a boundary.
        if(Set.of("section","article","blockquote").contains(element.normalName()))
            headings=new TreeMap<>(headings);
        if(element.normalName().matches("h[2-6]")&&!excluded(element,retainedNote)&&!CommentExtractor.outsidePrimary(element,primary)&&!CommentExtractor.hidden(element)) {
            int level=element.normalName().charAt(1)-'0';
            headings.tailMap(level).clear();
            String text=normalized(element.text());if(!text.isEmpty()) headings.put(level,text);
            return;
        }
        if (omit(element,primary,retainedNote)) return;
        var inline = new ArrayList<Node>();
        flatten(element, inline,primary,retainedNote);
        var chunks = new ArrayList<List<Node>>();
        var current = new ArrayList<Node>();
        int breaks = 0;
        for (Node node : inline) {
            if (node instanceof Element e && !e.normalName().equals("br")) {
                chunks.add(current); current = new ArrayList<>();
                chunks.add(List.of(e)); breaks = 0;
            } else if (node instanceof Element) {
                if (++breaks == 2) { chunks.add(current); current = new ArrayList<>(); }
                else current.add(node);
            } else {
                current.add(node);
                if (!normalized(((TextNode) node).getWholeText()).isEmpty()) breaks = 0;
            }
        }
        chunks.add(current);
        int index = 0;
        boolean whole = chunks.size() == 1 && !chunks.get(0).stream().anyMatch(n -> n instanceof Element e && !e.normalName().equals("br"));
        for (var chunk : chunks) {
            if (chunk.size() == 1 && chunk.get(0) instanceof Element e && !e.normalName().equals("br")) { collect(e, output,headings,primary,retainedNote); continue; }
            StringBuilder text = new StringBuilder();
            var links = new LinkedHashSet<String>();
            for (Node node : chunk) {
                if (node instanceof TextNode t) {
                    text.append(t.getWholeText());
                    Element anchor = t.parent() != null ? t.parent().closest("a[href]") : null;
                    if (anchor != null && !normalized(t.getWholeText()).isEmpty()) links.add(anchor.absUrl("href"));
                } else text.append(element.normalName().equals("pre")?'\n':' ');
            }
            // Code/configuration whitespace can carry meaning. Keep the same DOM boundary and selector.
            String value = element.normalName().equals("pre")
                ? text.toString().replace("\r\n","\n").replace('\r','\n').replaceAll("^\n+|\n+$", "")
                : normalized(text.toString());
            String path = selector(element) + (whole ? "" : "::sf-paragraph(" + index + ")");
            index++;
            // Standalone promotional actions inside an inserted block are not article prose.
            // Citation lists remain eligible (including entirely linked citations).
            boolean action = value.matches(".*(?:바로가기|더보기|구독하기|로그인)[ >›»→]*$") && !links.isEmpty();
            if (!value.isBlank() && !action) output.add(new Segment(path, value, List.copyOf(links),List.copyOf(headings.values()),element));
        }
    }
    private void flatten(Element root, List<Node> nodes,Element primary,Element retainedNote) {
        for (Node node : root.childNodes()) {
            if (node instanceof TextNode) nodes.add(node);
            else if (node instanceof Element e) {
                // SVG accessibility labels are not visible article prose. Skipping them
                // must not introduce an extra paragraph boundary in browser mapping.
                if (svgMetadata(e)) continue;
                if (CommentExtractor.hidden(e)) continue;
                if (omit(e,primary,retainedNote) || BLOCKS.contains(e.normalName()) || e.normalName().equals("br")) nodes.add(e);
                else flatten(e, nodes,primary,retainedNote);
            }
        }
    }

    // Scope extraction without cloning/removing nodes: source selectors must stay valid.
    private Element contentRoot(org.jsoup.nodes.Document document) {
        // A visible, unambiguous main landmark owns the reading region. An article
        // elsewhere can be an announcement; nested articles may be footnotes, not
        // competing full documents. Do not discard prose outside one such article.
        var mains=new ArrayList<Element>();
        for(var e:document.select("main, [role=main]"))
            if(!excluded(e)&&!CommentExtractor.hidden(e)&&!CommentExtractor.inside(e)&&contentSize(e)>0)mains.add(e);
        mains.removeIf(e->mains.stream().anyMatch(other->other!=e&&e.parents().contains(other)));
        Element main=mains.size()==1?mains.get(0):null;
        for (String selector : List.of("[itemprop~=articleBody]", "article", "main, [role=main]")) {
            if(selector.equals("article")) {
                // A single explicit authored-body wrapper is narrower than a page's main region.
                // Multiple disjoint post bodies are ambiguous; never choose the first feed item.
                var bodies=new ArrayList<Element>();
                for(var e:document.select("div,section,article")) {
                    if(main!=null&&e!=main&&!e.parents().contains(main))continue;
                    var names=new HashSet<>(e.classNames());names.add(e.id());
                    boolean declared=names.stream().map(n->n.replaceFirst("^_+", "")).anyMatch(n->n.matches("(?i)(?:article|post|entry|story)[-_](?:body|content)|(?:body|content)[-_](?:article|post|entry|story)"));
                    if(declared&&!excluded(e)&&!CommentExtractor.hidden(e)&&!CommentExtractor.inside(e)&&contentSize(e)>=80)bodies.add(e);
                }
                bodies.removeIf(e->bodies.stream().anyMatch(other->other!=e&&e.parents().contains(other)));
                if(bodies.size()==1)return bodies.get(0);
                if(main!=null)return main;
            }
            Element best = null;
            int size = 0;
            for (Element candidate : document.select(selector)) {
                if (excluded(candidate)||CommentExtractor.hidden(candidate)||CommentExtractor.inside(candidate)) continue;
                int candidateSize = contentSize(candidate);
                if (candidateSize > size) { best = candidate; size = candidateSize; }
            }
            if (best != null) return best;
        }
        // Older accessible pages may declare the reading region through a skip
        // link rather than main/article. Never rewrite the DOM or guess a site ID.
        Element skipContent=SkipContentRoot.find(document);
        if(skipContent!=null)return skipContent;
        // Plain documents may have no semantic container. Preserve the existing limits
        // rather than silently taking the first 200 items or dropping long paragraphs.
        return document.selectFirst("body") != null ? document.selectFirst("body") : document;
    }

    private int contentSize(Element root) {
        var segments = new ArrayList<Segment>();
        collect(root, segments);
        return segments.stream().mapToInt(s -> s.text().length()).sum();
    }

    // Repeated headline + publication-date rows describe a navigation feed, not
    // prose. Require all signals together; ordinary lists and citations stay intact.
    private boolean isDatedLinkList(Element element) {
        if (!Set.of("ul", "ol").contains(element.normalName())) return false;
        for (Element parent = element; parent != null; parent = parent.parent())
            if (Set.of("doc-bibliography", "doc-endnotes", "doc-footnote").contains(parent.attr("role"))) return false;
        var rows = element.children();
        if (rows.size() < 3) return false;
        var destinations = new HashSet<String>();
        for (Element row : rows) {
            if (!row.normalName().equals("li")) return false;
            var anchors = row.select("a[href]");
            if (anchors.size() != 1) return false;
            var anchor = anchors.first();
            String href = anchor.attr("href").trim();
            if (href.startsWith("#") || !destinations.add(href)) return false;
            int total = row.text().length();
            if (total == 0 || anchor.text().length() < total * 0.55) return false;
            boolean dated = !row.select("time[datetime]").isEmpty();
            for (Element sibling : row.children()) {
                if (sibling == anchor || !sibling.select("a").isEmpty()) continue;
                if (sibling.text().matches("\\d{4}[.\\-/]\\d{1,2}[.\\-/]\\d{1,2}(?:\\s+\\d{1,2}:\\d{2})?")) dated = true;
            }
            if (!dated) return false;
        }
        return true;
    }

    private boolean excluded(Element element) {return excluded(element,null);}
    private boolean excluded(Element element,Element retainedNote) {
        for (Element e = element; e != null; e = e.parent()) {
            if(retainedNote!=null&&e.normalName().equals("footer")&&retainedNote.parents().contains(e)&&!CommentExtractor.hidden(e))continue;
            if (NavigationChrome.isChrome(e) || isDatedLinkList(e) || EXCLUDED.contains(e.normalName()) || e.hasAttr("data-scrollfact-root") || e.id().equals("scrollfact-root") || e.hasAttr("hidden") || "true".equals(e.attr("aria-hidden"))) return true;
        }
        return false;
    }
    static String selector(Element element) {
        var parts = new ArrayDeque<String>();
        for (Element e = element; e != null && !e.normalName().equals("#root"); e = e.parent()) {
            int position = 1;
            for (Element previous = e.previousElementSibling(); previous != null; previous = previous.previousElementSibling())
                if (previous.normalName().equals(e.normalName())) position++;
            String tag = e.normalName();
            long siblings = e.parent() == null ? 1 : e.parent().children().stream().filter(sibling -> sibling.normalName().equals(tag)).count();
            parts.addFirst(siblings > 1 ? tag + ":nth-of-type(" + position + ")" : tag);
        }
        return String.join(" > ", parts);
    }
}
