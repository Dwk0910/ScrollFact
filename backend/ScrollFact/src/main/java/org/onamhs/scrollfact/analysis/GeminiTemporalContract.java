package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.onamhs.scrollfact.analysis.ReaderModels.*;

/** Korean literal-preservation check, not a multilingual time normalizer or semantic truth checker. */
final class GeminiTemporalContract {
    private static final Pattern HANGUL = Pattern.compile("[가-힣]");
    private static final Pattern TIME = Pattern.compile(
        "(?:(?:지난|이번|다음)\\s*(?:달|주|해|분기)|(?:이달|내달|내년|올해|작년|내일|오늘|어제)|(?:[0-9][0-9,.]*\\s*(?:년|개월|월|일|시간|시|분|초|주|분기)))"
        + "(?:\\s*(?:초순|중순|하순|초|중|말))?(?:\\s*(?:부터|까지|이내|이후|이전|경|쯤))?");
    private static String plain(String s) { return s.replace("*", "").replace("`", "").replace("_", ""); }
    static List<String> literals(String text) {
        var values = new LinkedHashSet<String>();
        var m = TIME.matcher(plain(text));
        while (m.find()) values.add(m.group());
        return List.copyOf(values);
    }
    private static Set<String> normalized(String text) {
        var result = new LinkedHashSet<String>();
        String ranges = plain(text).replaceAll("([0-9]+)\\s*(년|월|일)\\s*[~∼–]\\s*([0-9]+)\\s*(년|월|일)", "$1$2부터 $3$4까지");
        ranges = ranges.replaceAll("([0-9]+)\\s*[~∼–]\\s*([0-9]+)\\s*(년|월|일)", "$1$3부터 $2$3까지");
        literals(ranges).forEach(s -> result.add(s.replaceAll("\\s+", "")));
        return result;
    }
    static List<Map<String,Object>> mismatches(Output output, EvaluationInput input) {
        var originals = new HashMap<String,Passage>(); input.passages().forEach(p -> originals.put(p.id(),p));
        var errors = new ArrayList<Map<String,Object>>();
        for (var b : output.blocks()) {
            if (b.id().startsWith("image-") || !originals.containsKey(b.id())) continue;
            var original = originals.get(b.id()).text();
            // TIME recognizes Korean units only. An English date such as September 24, 2026
            // produces an empty set; comparing it with its Korean translation falsely calls
            // every translated date an invention and asks the model to delete valid details.
            // Foreign-language inputs require semantic review, not this Korean-only equality test.
            if (!HANGUL.matcher(original).find()) continue;
            if (!normalized(original).equals(normalized(b.summary())))
                errors.add(Map.of("blockId",b.id(),"requiredTemporalLiterals",literals(original)));
        }
        return errors;
    }
}
