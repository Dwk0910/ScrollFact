package org.onamhs.scrollfact.analysis;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
class ResearchMetricsTest {
    @TempDir Path temp;
    @Test void unknownUsageIsNotZeroAndTaskTotalsAreNotDoubleCounted()throws Exception {
        var m=new ObjectMapper();var ledger=m.readTree("""
        [{"label":"one","model":"m","status":"validated","httpCalls":2,"elapsedMs":100,
          "requestOrderingVersion":"research-stable-v1","generationScope":"repair_only_saved_draft","replayDraftSha256":"hash","credential":"PRIVATE","apiKey":"SECRET","usage":{"promptTokenCount":1000},
          "attempts":[{"number":1,"model":"m","http":503,"elapsedMs":10,"classification":"HTTP_503","inputTokens":null},
                      {"number":2,"model":"m","http":200,"elapsedMs":20,"inputTokens":20,"outputTokens":5,"thinkingTokens":7}]},
         {"label":"two","model":"m","status":"failed","httpCalls":1,"elapsedMs":200,
          "errorType":"ApiFailure","providerHttp":503,"providerStatus":"UNAVAILABLE","maximumHttpCalls":2},
         {"label":"pending","model":"m"}]
        """);
        var report=m.valueToTree(ResearchMetrics.report(ledger));var row=report.path("models").get(0);
        assertThat(row.path("tasks").asInt()).isEqualTo(3);
        assertThat(row.path("completedTasks").asInt()).isEqualTo(2);
        assertThat(row.path("structuralPassRate").asDouble()).isEqualTo(.5);
        assertThat(row.path("inputTokensKnownSum").asInt()).isEqualTo(20);
        assertThat(row.path("outputTokensKnownSum").asInt()).isEqualTo(5);
        assertThat(row.path("thinkingTokensKnownSum").asInt()).isEqualTo(7);
        assertThat(row.path("inputTokensUnknownAttempts").asInt()).isEqualTo(1);
        assertThat(row.path("missingAttemptRecords").asInt()).isEqualTo(1);
        assertThat(row.path("http2xxRateObserved").asDouble()).isEqualTo(.5);
        assertThat(row.path("taskLatencyP95Ms").asInt()).isEqualTo(200);
        assertThat(report.at("/tasks/0/requestOrderingVersion").asText()).isEqualTo("research-stable-v1");
        assertThat(report.at("/tasks/1/requestOrderingVersion").isNull()).isTrue();
        assertThat(report.at("/tasks/0/generationScope").asText()).isEqualTo("repair_only_saved_draft");
        assertThat(report.at("/tasks/0/replayDraftSha256").asText()).isEqualTo("hash");
        assertThat(report.at("/tasks/1/generationScope").isNull()).isTrue();
        assertThat(report.at("/tasks/1/errorType").asText()).isEqualTo("ApiFailure");
        assertThat(report.at("/tasks/1/providerHttp").asInt()).isEqualTo(503);
        assertThat(report.at("/tasks/1/providerStatus").asText()).isEqualTo("UNAVAILABLE");
        assertThat(report.at("/tasks/1/maximumHttpCalls").asInt()).isEqualTo(2);
        assertThat(report.toString()).doesNotContain("SECRET","PRIVATE","credential","apiKey");
        ResearchMetrics.write(temp,ledger,m);ResearchMetrics.write(temp,ledger,m);
        assertThat(Files.readString(temp.resolve("metrics/models.csv"))).contains("semanticQuality","not_scored");
    }
    @Test void usageZeroAndMissingStayDistinctAndFallbackIsAttributedToActualModel()throws Exception {
        var m=new ObjectMapper();var report=m.valueToTree(ResearchMetrics.report(m.readTree("""
        [{"model":"a","status":"failed","httpCalls":1,"attempts":[{"model":"b","http":200,"inputTokens":0,"outputTokens":0}]}]
        """)));
        var a=report.path("models").get(0);var b=report.path("models").get(1);
        assertThat(a.path("inputTokensKnownSum").isNull()).isTrue();
        assertThat(b.path("inputTokensKnownSum").asInt()).isZero();
        assertThat(b.path("inputTokensReportedAttempts").asInt()).isEqualTo(1);
        assertThat(b.path("thinkingTokensKnownSum").isNull()).isTrue();
        assertThat(b.path("structuralPassRate").isNull()).isTrue();
        assertThat(b.path("http2xxAttempts").asInt()).isEqualTo(1);
    }
    @Test void separatesDifferentTasksWithoutTurningSchemaSuccessIntoQuality()throws Exception {
        var m=new ObjectMapper();var ledger=m.readTree("""
        [{"model":"same","contract":"narrative","status":"validated","httpCalls":1,"attempts":[{"http":200,"elapsedMs":100,"inputTokens":50}]},
         {"model":"same","contract":"perspectives","status":"failed","httpCalls":1,"attempts":[{"http":503,"elapsedMs":900}]}]
        """);
        var before=ledger.deepCopy();var report=m.valueToTree(ResearchMetrics.report(ledger));
        assertThat(report.path("models").get(0).path("tasks").asInt()).isEqualTo(2);
        var rows=report.path("modelContracts");assertThat(rows).hasSize(2);
        assertThat(rows.get(0).path("contract").asText()).isEqualTo("narrative");
        assertThat(rows.get(0).path("structuralPassRate").asDouble()).isEqualTo(1);
        assertThat(rows.get(1).path("structuralPassRate").asDouble()).isZero();
        assertThat(rows.get(1).path("inputTokensKnownSum").isNull()).isTrue();
        assertThat(rows.get(0).path("semanticQuality").asText()).isEqualTo("not_scored");
        assertThat(ledger).isEqualTo(before);
        ResearchMetrics.write(temp,ledger,m);
        assertThat(Files.readString(temp.resolve("metrics/modelContracts.csv"))).contains("narrative","perspectives","not_scored");
    }
    @Test void csvEscapesQuotesNewlinesAndSpreadsheetFormulas(){
        var row=new LinkedHashMap<String,Object>();row.put("label","=SUM(1,2)");row.put("note","a\"b\nc");
        assertThat(ResearchMetrics.csv(List.of(row))).contains("\"'=SUM(1,2)\"","\"a\"\"b\nc\"");
    }
}
