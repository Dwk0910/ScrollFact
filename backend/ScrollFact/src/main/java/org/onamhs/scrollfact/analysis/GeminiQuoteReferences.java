package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.text.BreakIterator;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderContract.invalid;

/** Gemini-only wire contract. The public reader response and its validation stay unchanged. */
final class GeminiQuoteReferences {
    static final String INSTRUCTIONS = """

        출력 checks와 perspectives.entries에서는 quote 문자열을 생성하지 말고 각 block의 segments에 제공된
        quoteRef 또는 "all"을 선택한다. 해당 blockId와 동일한 구절만 선택한다. 서버가 원문을 복원한다.
        blocks의 segments는 원문을 순서대로 나눈 유일한 정본이다. text를 순서대로 이어 붙이면
        공백과 줄바꿈까지 원문 전체다. 각 segment의 quoteRef는 해당 구절을 가리킨다.
        quoteRef는 같은 block 안의 지역 식별자다. "all"은 해당 block의 segments 전체를 가리킨다.
        가능하면 판단에 해당하는 문장 참조를 선택하고 전체 문단을 불필요하게 인용하지 않는다.
        필수: summary를 작성하는 것과 checks를 작성하는 것은 별개다.
        외부 자료가 없더라도 기사·댓글의 구체적인 사실·수치·전망·평가를 checks에서 판단한다.
        확인하지 않은 사실은 needs_verification으로 표시하고 외부 대조를 하지 않았다고 설명한다.
        예: 원문에 “매출이 늘었다.”라는 주장만 있고 sources가 없다면,
        해당 문장의 quoteRef, status=needs_verification, reason=외부 자료와 대조하지 않았다는 설명,
        evidence=[]인 check를 반환한다. sources가 없다는 이유로 checks=[]를 반환하지 않는다.
        모든 article/comment block을 검토해 판단 대상이 있는데 checks가 비어 있으면 출력 전에 보완한다.
        단순 제목·판단할 내용이 없는 이미지 캡션에는 판단을 지어내지 않는다.
        각 block의 temporalLiterals는 원문의 시간 표현이다. summary에 이를 빠짐없이 같은 표현으로 보존한다.
        공백과 Markdown 강조 외에 날짜·범위·초/중/말·부터/까지를 바꾸거나 추가하지 않는다.
        원문에 없는 구체적인 시점, 수량, 조건, 인과관계를 추측해 보충하지 않는다.
        해설과 판단은 그대로 작성한다. evidence.quote는 기존대로 외부 sources에서 정확히 인용한다.
        """;
    record Reference(String blockId, String text) {}
    private final Map<String, Reference> references = new LinkedHashMap<>();
    private final boolean commentLineBoundaries;
    private final List<SourceMarkup> markup;

    GeminiQuoteReferences(EvaluationInput input) { this(input, false); }

    // Opt-in internal reference experiment; never changes passage IDs or UI navigation.
    GeminiQuoteReferences(EvaluationInput input, boolean commentLineBoundaries) {
        this.commentLineBoundaries = commentLineBoundaries;
        this.markup = input.context() == null ? List.of() : input.context().markup();
        for (var passage : input.passages()) {
            references.put(passage.id() + ":all", new Reference(passage.id(), passage.text()));
            int index = 0;
            for (String raw : rawSegments(passage)) {
                String exact = raw.strip();
                if (!exact.isBlank()) references.put(passage.id() + ":s" + (++index), new Reference(passage.id(), exact));
            }
        }
    }

    Map<String, Reference> values() { return Collections.unmodifiableMap(references); }

    // Raw segments retain every UTF-16 code unit. Model never computes character offsets.
    List<Map<String, Object>> blocks(EvaluationInput input) {
        var blocks = new ArrayList<Map<String, Object>>();
        for (var passage : input.passages()) {
            var segments = new ArrayList<Map<String, String>>();
            int index = 0;
            for (String raw : rawSegments(passage)) {
                var segment = new LinkedHashMap<String, String>();
                if (!raw.isBlank()) segment.put("quoteRef", "s" + (++index));
                segment.put("text", raw);
                segments.add(segment);
            }
            blocks.add(Map.of("id", passage.id(), "segments", segments, "temporalLiterals", GeminiTemporalContract.literals(passage.text()), "sourceKind",
                passage.id().startsWith("comment-") ? "comment" : passage.id().startsWith("image-") ? "image" : "article"));
        }
        return blocks;
    }

    private List<String> rawSegments(Passage passage) {
        String text=passage.text();
        var ends=new TreeSet<Integer>();
        var splitter=BreakIterator.getSentenceInstance(Locale.KOREAN);
        splitter.setText(text);
        for(int end=splitter.first();end!=BreakIterator.DONE;end=splitter.next()) if(end>0) ends.add(end);
        if(commentLineBoundaries && passage.id().startsWith("comment-")) {
            var breaks=java.util.regex.Pattern.compile("\\R").matcher(text);
            while(breaks.find()) ends.add(breaks.end());
        }
        var codeBoundaries=CodeQuoteBoundaries.analyze(text);
        // DOM offsets apply only to the exact captured source, never to generated prose.
        for(var mark:markup) {
            if(!"code".equals(mark.tag()) || !passage.id().equals(mark.sourceId())
                || mark.start()<0 || mark.end()>text.length() || mark.end()<=mark.start()
                || !text.substring(mark.start(),mark.end()).equals(mark.text())) continue;
            codeBoundaries.interiors().set(mark.start()+1,mark.end());
        }
        ends.addAll(codeBoundaries.blockEdges());
        ends.removeIf(codeBoundaries.interiors()::get);
        var raw=new ArrayList<String>();int start=0;
        for(int end:ends) {raw.add(text.substring(start,end));start=end;}
        return raw;
    }

    ObjectNode schema(ObjectMapper mapper, EvaluationInput input) {
        ObjectNode schema = mapper.valueToTree(ReaderContract.schema(input));
        var block = schema.at("/properties/blocks/items/properties");
        var entry = schema.at("/properties/perspectives/items/properties/entries/items");
        var ids = mapper.createArrayNode();
        var perspectiveIds = mapper.createArrayNode();
        boolean hasComments=input.passages().stream().anyMatch(p -> p.id().startsWith("comment-"));
        input.passages().forEach(p -> {
            ids.add(p.id());
            if (!p.id().startsWith("image-") && (!hasComments || p.id().startsWith("comment-"))) perspectiveIds.add(p.id());
        });
        ((ObjectNode) block.path("id")).set("enum", ids);
        ((ObjectNode) entry.at("/properties/blockId")).set("enum", perspectiveIds);
        // An image-only input cannot produce perspectives; avoid an empty enum schema.
        if (perspectiveIds.isEmpty()) {
            ((ObjectNode) entry.at("/properties/blockId")).remove("enum");
            ((ObjectNode) schema.at("/properties/perspectives")).put("maxItems", 0);
        }
        var allowedRefs = mapper.createArrayNode();
        references.keySet().stream().map(k -> k.substring(k.lastIndexOf(':') + 1)).distinct().forEach(allowedRefs::add);
        ((ObjectNode) block.path("checks")).put("description",
            "이 문단의 사실 주장·추정·가치판단에 대한 구절 판단을 반드시 작성한다. 외부 sources가 없다는 이유로 checks를 비우지 않는다. 외부와 대조하지 않은 사실 주장은 needs_verification, 가치판단은 opinion이다. 판단할 주장이 없는 제목·단순 캡션 등만 빈 배열로 둔다. quoteRef는 같은 block의 segments에서 선택한다.");
        var check = block.at("/checks/items");
        for (var item : List.of(check, entry)) {
            var properties = (ObjectNode) item.path("properties");
            var ref = mapper.createObjectNode().put("type", "string");
            ref.set("enum", allowedRefs);
            var renamed=mapper.createObjectNode();
            properties.fields().forEachRemaining(field -> {
                if(field.getKey().equals("quote")) renamed.set("quoteRef",ref);
                else renamed.set(field.getKey(),field.getValue());
            });
            ((ObjectNode)item).set("properties",renamed);
            var required = (ArrayNode) item.path("required");
            for (int i = 0; i < required.size(); i++) {
                if (required.get(i).asText().equals("quote")) required.set(i, mapper.getNodeFactory().textNode("quoteRef"));
            }
        }
        if (input.sources().stream().noneMatch(SourceDocument::available)) {
            ((ObjectNode) check.at("/properties/status")).set("enum",
                mapper.createArrayNode().add("needs_verification").add("opinion"));
        }
        return schema;
    }

    void restore(JsonNode decoded) {
        if (decoded == null || !decoded.isObject() || !decoded.path("blocks").isArray()
            || !decoded.path("perspectives").isArray()) throw invalid("OUTPUT_SHAPE", "/");
        for (int bi = 0; bi < decoded.path("blocks").size(); bi++) {
            var block = decoded.path("blocks").get(bi); String bp = "/blocks/" + bi;
            if (!block.path("checks").isArray()) throw invalid("OUTPUT_SHAPE", bp + "/checks");
            for (int ci = 0; ci < block.path("checks").size(); ci++)
                restoreQuote(block.path("checks").get(ci), block.path("id").asText(), bp + "/checks/" + ci);
        }
        restorePerspectives(decoded);
    }

    void restorePerspectives(JsonNode decoded) {
        if (decoded == null || !decoded.isObject() || !decoded.path("perspectives").isArray())
            throw invalid("OUTPUT_SHAPE", "/perspectives");
        for (int pi = 0; pi < decoded.path("perspectives").size(); pi++) {
            var perspective = decoded.path("perspectives").get(pi); String pp = "/perspectives/" + pi;
            if (!perspective.path("entries").isArray()) throw invalid("OUTPUT_SHAPE", pp + "/entries");
            for (int ei = 0; ei < perspective.path("entries").size(); ei++) {
                var entry = perspective.path("entries").get(ei);
                restoreQuote(entry, entry.path("blockId").asText(), pp + "/entries/" + ei);
            }
        }
    }

    private void restoreQuote(JsonNode node, String blockId, String path) {
        if (!(node instanceof ObjectNode object) || !node.path("quoteRef").isTextual()
            || node.has("quote")) throw invalid("QUOTE_REF_FORMAT", path + "/quoteRef");
        var selected = references.get(blockId + ":" + node.path("quoteRef").asText());
        if (selected == null || !selected.blockId().equals(blockId)) throw invalid("UNKNOWN_QUOTE_REF", path + "/quoteRef");
        object.remove("quoteRef");
        object.put("quote", selected.text());
    }
}
