package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AnalysisEventsTest {
    @Test void sendsValidatedBodyBeforeTerminalAndClosesWithoutDeletingJob() throws Exception {
        var service=mock(AnalysisService.class);
        var running=new JobView("job","snapshot","running","summarizing",null,null,null,null);
        var done=new JobView("job","snapshot","completed",null,null,null,null,null);
        var preview=new AnalysisService.Preview(List.of(new ReadingNarrative.Unit("unit-1",List.of("section-1"),"먼저 읽는 해설",
            List.of(new ReadingNarrative.Paragraph(List.of("section-1"),"준비된 본문입니다.")))));
        when(service.get("job")).thenReturn(running);
        when(service.frame("job")).thenReturn(new AnalysisService.StreamFrame(running,preview),new AnalysisService.StreamFrame(done,preview));
        var events=new AnalysisEvents(service);
        try {
            var mvc=MockMvcBuilders.standaloneSetup(new AnalysisController(mock(UploadReader.class),service,events)).build();
            var request=mvc.perform(get("/v1/analyses/job/events")).andReturn();
            assertThat(request.getRequest().isAsyncStarted()).isTrue();
            request.getAsyncResult(3000);
            var text=mvc.perform(asyncDispatch(request)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            assertThat(text).contains("event:analysis","먼저 읽는 해설","completed");
            assertThat(text.indexOf("준비된 본문입니다.")).isLessThan(text.indexOf("completed"));
            assertThat(text.indexOf("준비된 본문입니다.")).isEqualTo(text.lastIndexOf("준비된 본문입니다."));
            verify(service,never()).delete(any());
        } finally {events.shutdown();}
    }
}
