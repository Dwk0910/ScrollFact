package org.onamhs.scrollfact.analysis;

import java.util.*;
import java.util.regex.Pattern;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

/** Review candidates only: literal equivalence cannot establish semantic fidelity. */
final class NarrativeLiteralAudit {
    private static final Pattern VERSION = Pattern.compile(
        "(?<![\\w.])(?:\\^|~|>=|<=|>|<|=)?\\s*\\d+\\.\\d+(?:\\.\\d+)?(?:-[a-zA-Z0-9.-]+)?(?![\\w.])");
    // Missing surface forms are review clues, never proof that the date/event relation changed.
    private static final Pattern RELATIVE_DAY = Pattern.compile(
        "(?<![가-힣])(?:다음\\s*날|이전\\s*날|전날|당일|이날|그날|같은\\s*날|익일)(?:부터|까지|이후|이전)?");
    record Hint(String unitId, String sourceId, String kind, String literal) {}

    static List<Hint> missing(List<ReadingNarrative.Unit> units, List<Passage> passages) {
        var originals = new HashMap<String,String>();
        ReadingNarrative.body(passages).forEach(p -> originals.put(p.id(),p.text()));
        var hints = new LinkedHashSet<Hint>();
        for (var unit : units) for (var id : unit.sourceIds()) {
            String source = originals.get(id);
            if (source == null) continue;
            String linked = String.join("\n", unit.paragraphs().stream()
                .filter(p -> p.sourceIds().contains(id)).map(ReadingNarrative.Paragraph::text).toList());
            var outputTimes = normalized(GeminiTemporalContract.literals(linked));
            for (var literal : GeminiTemporalContract.literals(source))
                if (!outputTimes.contains(normalize(literal))) hints.add(new Hint(unit.id(),id,"temporal",literal));
            var outputDays = relativeDays(linked);
            for (var literal : relativeDays(source))
                if (!outputDays.contains(literal)) hints.add(new Hint(unit.id(),id,"relative_day_surface",literal));
            var outputVersions = versions(linked);
            for (var literal : versions(source))
                if (!outputVersions.contains(literal)) hints.add(new Hint(unit.id(),id,"version_like",literal));
        }
        return List.copyOf(hints);
    }
    private static String normalize(String value) { return value.replaceAll("\\s+", ""); }
    private static Set<String> relativeDays(String text) {
        var result = new LinkedHashSet<String>();
        var matcher = RELATIVE_DAY.matcher(text.replace("`", "").replace("**", ""));
        while (matcher.find()) result.add(normalize(matcher.group()));
        return result;
    }
    private static Set<String> normalized(List<String> values) {
        var result = new LinkedHashSet<String>(); values.forEach(v -> result.add(normalize(v))); return result;
    }
    private static Set<String> versions(String text) {
        var result = new LinkedHashSet<String>();
        var matcher = VERSION.matcher(text.replace("`", "").replace("**", ""));
        while (matcher.find()) result.add(normalize(matcher.group()));
        return result;
    }
}
