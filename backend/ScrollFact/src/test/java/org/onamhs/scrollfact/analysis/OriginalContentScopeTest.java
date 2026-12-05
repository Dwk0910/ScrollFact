package org.onamhs.scrollfact.analysis;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class OriginalContentScopeTest {
    @Test void originalReadingKeepsAllLinksWithoutApplyingExternalFetchBudget() {
        String links = java.util.stream.IntStream.range(0, 45)
            .mapToObj(i -> "<a href='https://evidence.example/" + i + "'>자료" + i + "</a>").collect(java.util.stream.Collectors.joining(" "));
        String html = "<article><p>자료를 소개하는 원문입니다. " + links + "</p><p>다음 문단입니다.</p></article>";
        var parser = new HtmlParser();
        var original = parser.parseOriginal(html, "https://article.example/post");
        assertThat(original.sourceUrls()).hasSize(45);
        assertThat(original.passages()).hasSize(2);
        assertThat(original.passages().get(1).text()).isEqualTo("다음 문단입니다.");
        assertThatThrownBy(() -> parser.parse(html, "https://article.example/post")).isInstanceOf(ApiFailure.class);
    }

    @Test void originalOnlyInputCannotCertifyFactsOrInventExternalEvidence() {
        var input = new EvaluationInput(new DocumentInfo("https://article.example", "글"),
            List.of(new Passage("section-1", "#p", "지원자는 30명입니다.")), List.of());
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var allowed = mapper.valueToTree(ReaderContract.schema(input)).at("/properties/blocks/items/properties/checks/items/properties/status/enum");
        assertThat(allowed.toString()).isEqualTo("[\"needs_verification\",\"opinion\"]");
        for (String status : List.of("supported", "contradicted", "contested")) {
            var block = new ReaderModels.Block("section-1", "body", "지원 현황", "지원자는 30명이라고 해요.",
                List.of(new ReaderModels.Check("30명", status, "주장", List.of())));
            assertThatThrownBy(() -> ReaderContract.validate(new ReaderModels.Output(List.of(block), List.of()), input))
                .isInstanceOf(ReaderValidationFailure.class);
        }
    }
}
