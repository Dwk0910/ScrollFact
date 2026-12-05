package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;

class WorkProgressTest {
    @Test void originalOperationSurvivesProviderEventsAndMovesToNextOperation() {
        var progress = new WorkProgress("images",4,3,true,2,2,1,0,0,0);
        for (String operation : new String[]{"reading_body","reading_sources","reading_opinions"}) {
            progress = progress.ai(new AiProgress(operation,0,0,0));
            for (String activity : new String[]{"requesting","rate_wait","retry_wait","repairing","validating"}) {
                progress = progress.ai(new AiProgress(activity,2,4,1234));
                assertThat(progress.operation()).isEqualTo(operation);
                assertThat(progress.stage()).isEqualTo(activity);
                assertThat(progress.attempt()).isEqualTo(2);
                assertThat(progress.retryAt()).isEqualTo(1234);
                assertThat(progress.paragraphs()).isEqualTo(4);
                assertThat(progress.comments()).isEqualTo(3);
                assertThat(progress.imagesFailed()).isEqualTo(1);
            }
        }
    }
    @Test void legacyProgressHasNoInventedOperationAndKeepsItsJsonFields() throws Exception {
        var mapper = new ObjectMapper();
        var legacy = new WorkProgress("requesting",1,0,false,0,0,0,1,4,0)
            .ai(new AiProgress("validating",0,0,0));
        var json = mapper.readTree(mapper.writeValueAsString(legacy));
        assertThat(json.has("operation")).isFalse();
        assertThat(json.size()).isEqualTo(10);
        var original = mapper.readTree(mapper.writeValueAsString(legacy.ai(new AiProgress("reading_body",0,0,0))));
        assertThat(original.path("operation").asText()).isEqualTo("reading_body");
    }
}
