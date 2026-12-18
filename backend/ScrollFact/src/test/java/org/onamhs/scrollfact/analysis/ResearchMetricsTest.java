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
    @Test void productionTimeoutAndPartialWorkRemainInLatencyDenominator()throws Exception {
        var m=new ObjectMapper();var report=m.valueToTree(ResearchMetrics.report(m.readTree("""
        [{"model":"m","status":"review_partial","elapsedMs":150094,"httpCalls":2,
          "usage":{"promptTokenCount":0,"outputIncludingThoughts":0},
          "attempts":[{"http":0,"elapsedMs":90010,"classification":"CLIENT_TIMEOUT"},
                      {"http":0,"elapsedMs":58661,"classification":"CLIENT_TIMEOUT"}]},
         {"model":"m","status":"inventory_partial","elapsedMs":60000},
         {"model":"m","status":"review_completed_not_quality_pass","elapsedMs":41000},
         {"model":"m","status":"inventory_collected_not_quality_pass","elapsedMs":14000},
         {"model":"m","status":"pending"}]
        """)));
        var row=report.path("models").get(0);
        assertThat(row.path("completedTasks").asInt()).isEqualTo(4);
        assertThat(row.path("structurallyValidatedTasks").asInt()).isEqualTo(2);
        assertThat(row.path("structuralPassRate").asDouble()).isEqualTo(.5);
        assertThat(row.path("taskLatencySamples").asInt()).isEqualTo(4);
        assertThat(row.path("taskLatencyP95Ms").asLong()).isEqualTo(150094);
        assertThat(row.path("inputTokensKnownSum").isNull()).isTrue();
        assertThat(row.path("inputTokensUnknownAttempts").asInt()).isEqualTo(2);
        assertThat(row.path("semanticQuality").asText()).isEqualTo("not_scored");
    }
    @Test void configurationGroupsUseObservedSettingsAndKeepLegacyClaimsSeparate()throws Exception {
        var mapper=new ObjectMapper();var ledger=mapper.createArrayNode();
        for(String requested:List.of("","HIGH")) {
            var task=ledger.addObject().put("model","same").put("contract","context-connection-graph").put("status","failed");
            new ResearchThinkingMetadata(task,requested,false).finalRequest(mapper.writeValueAsBytes(mapper.readTree("""
                {"generationConfig":{"thinkingConfig":{"thinkingLevel":"HIGH"}}}
                """)),mapper);
        }
        var actualDefault=ledger.addObject().put("model","same").put("contract","context-connection-graph").put("status","failed");
        new ResearchThinkingMetadata(actualDefault,"HIGH",false).finalRequest(mapper.writeValueAsBytes(mapper.createObjectNode()),mapper);
        ledger.addObject().put("model","same").put("contract","context-connection-graph").put("status","failed").put("thinkingLevel","HIGH");
        var before=ledger.deepCopy();var report=mapper.valueToTree(ResearchMetrics.report(ledger));
        assertThat(report.path("modelThinkingConfigurations")).hasSize(3);
        var high=report.at("/modelThinkingConfigurations/0");
        assertThat(high.path("thinkingLevel").asText()).isEqualTo("HIGH");
        assertThat(high.path("thinkingLevelProvenance").asText()).isEqualTo("final_request_bytes");
        assertThat(high.path("tasks").asInt()).isEqualTo(2);
        assertThat(report.at("/modelThinkingConfigurations/1/thinkingLevel").asText()).isEqualTo("provider_default");
        assertThat(report.at("/modelThinkingConfigurations/2/thinkingLevelProvenance").asText()).isEqualTo("legacy_unverified");
        assertThat(report.at("/tasks/0/requestedThinkingLevel").asText()).isEqualTo("unspecified");
        assertThat(report.at("/tasks/1/requestedThinkingLevel").asText()).isEqualTo("HIGH");
        assertThat(report.at("/tasks/0/thinkingObservationComplete").asBoolean()).isTrue();
        assertThat(report.at("/tasks/0/thinkingRequestCount").asInt()).isEqualTo(1);
        assertThat(report.at("/tasks/3/thinkingObservationComplete").isNull()).isTrue();
        assertThat(ledger).isEqualTo(before);
        ResearchMetrics.write(temp,ledger,mapper);
        assertThat(Files.readString(temp.resolve("metrics/modelThinkingConfigurations.csv"))).contains("final_request_bytes","legacy_unverified","provider_default");
        assertThat(Files.readString(temp.resolve("metrics/tasks.csv"))).contains("requestedThinkingLevel","thinkingLevelProvenance","thinkingObservationComplete");
    }
    @Test void distinctThinkingBudgetsAreNotCombinedAsOneConfiguration()throws Exception {
        var mapper=new ObjectMapper();var ledger=mapper.createArrayNode();
        for(int budget:List.of(-1,1024)) {
            var task=ledger.addObject().put("model","same").put("contract","narrative");
            var request=mapper.createObjectNode();request.putObject("generationConfig").putObject("thinkingConfig").put("thinkingBudget",budget);
            new ResearchThinkingMetadata(task,"",false).finalRequest(mapper.writeValueAsBytes(request),mapper);
        }
        var report=mapper.valueToTree(ResearchMetrics.report(ledger));
        assertThat(report.path("modelThinkingConfigurations")).hasSize(2);
        assertThat(report.at("/modelThinkingConfigurations/0/thinkingConfiguration").asText()).contains("-1");
        assertThat(report.at("/modelThinkingConfigurations/1/thinkingConfiguration").asText()).contains("1024");
    }
}
