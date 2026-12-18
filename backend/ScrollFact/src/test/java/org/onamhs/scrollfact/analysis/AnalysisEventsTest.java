package org.onamhs.scrollfact.analysis;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.onamhs.scrollfact.analysis.AnalysisModels.*;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AnalysisEventsTest {
    @Test void sendsIncreasingCheckedCardSnapshotsBeforeTerminalWithExplicitNullForFirstBody() throws Exception {
        var service=mock(AnalysisService.class);
        var running=new JobView("job","snapshot","running","summarizing",null,null,null,null);
        var done=new JobView("job","snapshot","completed",null,null,null,null,null);
        var document=new DocumentInfo("https://example.org/source","원문 제목");
        var passages=List.of(new Passage("s1","#one","내보내기 기능"),new Passage("s2","#two","소유자 조건"));
        var units=List.of(new ReadingNarrative.Unit("reading-unit-1",List.of("s1","s2"),"먼저 확인한 본문",
            List.of(new ReadingNarrative.Paragraph(List.of("s1","s2"),"내보내기와 권한을 함께 읽어요."))));
        var card=new ContextGuard.Card("context-1","condition","권한 조건을 함께 읽기",new ContextGuard.Quote("s1","내보내기 기능"),
            List.of(new ContextGuard.Quote("s2","소유자 조건")),"소유자가 사용할 수 있는 기능이에요.","이 원문의 권한 조건이에요.");
        var report=new ContextGuard.Report("partial",List.of(card),0,
            new ContextGuard.Coverage("model_review",List.of(),List.of("$title","s1","s2")));
        var body=new AnalysisService.Preview(units,1,document,passages,null);
        var cards=new AnalysisService.Preview(units,2,document,passages,report);
        when(service.get("job")).thenReturn(running);
        when(service.frame("job")).thenReturn(new AnalysisService.StreamFrame(running,body),
            new AnalysisService.StreamFrame(running,cards),new AnalysisService.StreamFrame(running,cards),new AnalysisService.StreamFrame(done,cards));
        var events=new AnalysisEvents(service);
        try {
            var mapper=new com.fasterxml.jackson.databind.ObjectMapper().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL);
            var mvc=MockMvcBuilders.standaloneSetup(new AnalysisController(mock(UploadReader.class),service,events))
                .setMessageConverters(new org.springframework.http.converter.json.MappingJackson2HttpMessageConverter(mapper)).build();
            var request=mvc.perform(get("/v1/analyses/job/events")).andReturn();request.getAsyncResult(3000);
            var text=mvc.perform(asyncDispatch(request)).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
            var frames=new ArrayList<com.fasterxml.jackson.databind.JsonNode>();
            for(String line:text.split("\\R"))if(line.startsWith("data:"))frames.add(mapper.readTree(line.substring(5)));
            assertThat(frames).hasSize(3);
            assertThat(frames.get(0).at("/preview/revision").asLong()).isEqualTo(1);
            assertThat(frames.get(0).path("preview").has("contextGuard")).isTrue();
            assertThat(frames.get(0).at("/preview/contextGuard").isNull()).isTrue();
            assertThat(frames.get(1).at("/preview/revision").asLong()).isEqualTo(2);
            assertThat(frames.get(1).at("/preview/contextGuard/status").asText()).isEqualTo("partial");
            assertThat(frames.get(1).at("/preview/contextGuard/cards/0/heading").asText()).isEqualTo(card.heading());
            assertThat(frames.get(1).at("/preview/contextGuard/coverage/unreviewedSourceIds").size()).isEqualTo(3);
            assertThat(frames.get(1).at("/job/status").asText()).isEqualTo("running");
            assertThat(frames.get(2).at("/job/status").asText()).isEqualTo("completed");
            assertThat(frames.get(2).hasNonNull("preview")).isFalse();
            for(var frame:frames) {
                assertThat(frame.at("/job/analysisId").asText()).isEqualTo("job");
                assertThat(frame.at("/job/snapshotId").asText()).isEqualTo("snapshot");
            }
            verify(service,never()).delete(any());
        }finally{events.shutdown();}
    }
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
