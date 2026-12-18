package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
/** Offline corpus export: reads previously downloaded public HTML, makes no network calls. */
@EnabledIfEnvironmentVariable(named="SCROLLFACT_CORPUS_ROOT",matches=".+")
class PageExtractionResearchTest {
    @Test void exportProductionParserInputsForQualityResearch() throws Exception {
        var root=Path.of(System.getenv("SCROLLFACT_CORPUS_ROOT"));var mapper=new ObjectMapper();var report=new ArrayList<Map<String,Object>>();
        boolean originalOnly = "true".equals(System.getenv("SCROLLFACT_ORIGINAL_ONLY"));
        if(!originalOnly && Files.exists(root.resolve("rust-184.html"))) {
            var original=org.jsoup.Jsoup.parse(Files.readString(root.resolve("rust-184.html")));
            var copy=original.clone();copy.select("a[href]").forEach(a->a.removeAttr("href"));
            org.assertj.core.api.Assertions.assertThat(copy.text()).isEqualTo(original.text());
            Files.writeString(root.resolve("rust-184-text-only-research.html"),copy.outerHtml());
        }
        var cases=new ArrayList<>(List.of(
            List.of("naver-1274787","https://n.news.naver.com/article/215/0001274787?cds=news_media_pc","'80조 구원투수' 없었으면 어쩔 뻔…개미 내년에도 잘 부탁"),
            List.of("nasa-clipper","https://www.nasa.gov/news-release/liftoff-nasas-europa-clipper-sails-toward-ocean-moon-of-jupiter/","Liftoff! NASA’s Europa Clipper Sails Toward Ocean Moon of Jupiter"),
            List.of("kubernetes-131","https://kubernetes.io/blog/2024/07/19/kubernetes-1-31-upcoming-changes/","Kubernetes Removals and Major Changes In v1.31"),
            List.of("rust-184","https://blog.rust-lang.org/2025/01/09/Rust-1.84.0/","Announcing Rust 1.84.0"),
            List.of("rust-184-text-only-research","https://blog.rust-lang.org/2025/01/09/Rust-1.84.0/","Announcing Rust 1.84.0")));
        // New snapshots can be evaluated without editing the fixed historical corpus or its outputs.
        var manifest=root.resolve("corpus-manifest.json");
        if(Files.exists(manifest)) {
            var rows=mapper.readTree(Files.readString(manifest));
            if(!rows.isArray())throw new IllegalArgumentException("Corpus manifest must be an array");
            var names=new HashSet<String>();cases.forEach(row->names.add(row.get(0)));
            for(var row:rows) {
                if(!row.isArray()||row.size()!=3||!row.get(0).isTextual()||!row.get(1).isTextual()||!row.get(2).isTextual()
                    ||!row.get(0).asText().matches("[a-zA-Z0-9_-]+")||!names.add(row.get(0).asText()))
                    throw new IllegalArgumentException("Invalid or duplicate corpus entry");
                cases.add(List.of(row.get(0).asText(),row.get(1).asText(),row.get(2).asText()));
            }
        }
        for(var row:cases) {
            if(!Files.exists(root.resolve(row.get(0)+".html")))continue;
            String html=Files.readString(root.resolve(row.get(0)+".html"));
            var observation=new LinkedHashMap<String,Object>();
            observation.put("case",row.get(0));
            observation.put("htmlSha256",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                .digest(html.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
            long started=System.nanoTime();
            AnalysisModels.ParsedPage page;
            try {
                var parser = new HtmlParser();
                page = originalOnly ? parser.parseOriginal(html,row.get(1)) : parser.parse(html,row.get(1));
            }
            catch(ApiFailure failure) {
                observation.put("elapsedMillis",(System.nanoTime()-started)/1_000_000);
                observation.put("status","extraction_failed");observation.put("code",failure.code);
                // Offline diagnosis only: use the actual parser's scope/segment logic, not a replacement extractor.
                var doc=html.startsWith("<!--scrollfact-dom-v1-->")?org.jsoup.Jsoup.parse(html,row.get(1),org.jsoup.parser.Parser.xmlParser()):org.jsoup.Jsoup.parse(html,row.get(1));var parser=new HtmlParser();
                var rootMethod=HtmlParser.class.getDeclaredMethod("contentRoot",org.jsoup.nodes.Document.class);rootMethod.setAccessible(true);
                var primary=StructuredContentRoot.find(doc);var selected=primary;if(selected==null)selected=(org.jsoup.nodes.Element)rootMethod.invoke(parser,doc);
                var collectMethod=HtmlParser.class.getDeclaredMethod("collect",org.jsoup.nodes.Element.class,List.class,java.util.TreeMap.class,org.jsoup.nodes.Element.class);collectMethod.setAccessible(true);
                var segments=new ArrayList<Object>();collectMethod.invoke(parser,selected,segments,new java.util.TreeMap<Integer,String>(),primary);
                var samples=new ArrayList<String>();int total=0;
                for(int i=0;i<segments.size();i++) {
                    var segment=segments.get(i);var textMethod=segment.getClass().getDeclaredMethod("text");textMethod.setAccessible(true);
                    String text=(String)textMethod.invoke(segment);total+=text.length();
                    if(i<5||i>=segments.size()-5)samples.add(text);
                }
                observation.put("diagnosticScope",HtmlParser.selector(selected));observation.put("diagnosticSegments",segments.size());observation.put("diagnosticCharacters",total);observation.put("diagnosticEnds",samples);
                report.add(observation);continue;
            }
            observation.put("elapsedMillis",(System.nanoTime()-started)/1_000_000);
            observation.put("status","extracted_not_quality_verified");
            var data=Map.of("document",new AnalysisModels.DocumentInfo(row.get(1),row.get(2)),"passages",page.passages(),"comments",page.comments(),"sources",List.of(),"context",page.context());
            Files.write(root.resolve((originalOnly ? "r2-case-original-" : "case-parsed-")+row.get(0)+".json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(data));
            observation.putAll(Map.of("passages",page.passages().size(),"sourceLinks",page.sourceUrls().size(),"comments",page.comments().size(),"images",page.images().size(),"headings",page.context().headings().size(),"publishedAt",page.context().publishedAt()));
            observation.put("sourceCharactersUtf16",page.passages().stream().mapToInt(p->p.text().length()).sum());
            var staticDom=org.jsoup.Jsoup.parse(html,row.get(1));
            var mismatches=new ArrayList<String>();var unauditedSelectors=new ArrayList<String>();
            for(var passage:page.passages()) {
                // Synthetic paragraph offsets require the production range locator, not
                // Jsoup's CSS parser. Record them as unaudited rather than a false match.
                if(passage.selector().contains("::sf-paragraph(")){unauditedSelectors.add(passage.id());continue;}
                var node=staticDom.selectFirst(passage.selector());
                if(node==null||!compact(node.text()).equals(compact(passage.text())))mismatches.add(passage.id());
            }
            observation.put("staticSelectorTextMismatches",mismatches);
            observation.put("staticSelectorUnauditedIds",unauditedSelectors);
            var main=staticDom.selectFirst("main");
            if(main!=null) {
                String extracted=page.passages().stream().map(p->compact(p.text())).collect(java.util.stream.Collectors.joining());
                var absent=new ArrayList<String>();
                for(var paragraph:main.select("p")) {
                    String text=compact(paragraph.text());
                    if(!text.isEmpty()&&!extracted.contains(text))absent.add(paragraph.text());
                }
                observation.put("staticMainParagraphsNotFound",absent);
            }
            observation.put("staticAuditBoundary","Whitespace-insensitive static DOM text comparison; dynamic content, image pixels and semantic completeness are not verified.");
            observation.put("qualityStatus","not_scored");
            report.add(observation);
        }
        if(report.isEmpty())throw new IllegalArgumentException("No corpus HTML cases were processed. Check corpus-manifest.json and its matching HTML filenames.");
        Files.write(root.resolve(originalOnly ? "r2-original-extraction-report.json" : "production-extraction-report.json"),mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(report));
    }
    private static String compact(String text){return text.replaceAll("(?U)\\s+","");}
}
