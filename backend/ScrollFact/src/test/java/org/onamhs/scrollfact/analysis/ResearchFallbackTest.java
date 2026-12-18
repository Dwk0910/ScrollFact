package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ResearchFallbackTest {
 @Test void waitingProviderImmediatelyHandsSameEvidenceToNextProvider()throws Exception {
  var payload=new ObjectMapper().readTree("{\"contents\":[{\"text\":\"exact read evidence\"}]}");
  var calls=new ArrayList<String>();
  var session=ResearchFallback.session(List.of((p,progress)->{calls.add("first");progress.accept(new AnalysisModels.AiProgress("rate_wait",0,1,99999));fail();return null;},(p,progress)->{calls.add("second");assertEquals(payload,p);return p;}),100);
  assertEquals(payload,session.call(payload,p->{}));assertEquals(List.of("first","second"),calls);
  assertEquals(payload,session.call(payload,p->{}));assertEquals(List.of("first","second","second"),calls);
 }
 @Test void slowProviderIsCancelledBeforeAlternativeReturns()throws Exception {
  var payload=new ObjectMapper().createObjectNode();var cancelled=new java.util.concurrent.CountDownLatch(1);
  var session=ResearchFallback.session(List.of((p,progress)->{try{Thread.sleep(5000);return p;}catch(InterruptedException e){cancelled.countDown();throw e;}},(p,progress)->p),30);
  assertEquals(payload,session.call(payload,p->{}));assertTrue(cancelled.await(1,java.util.concurrent.TimeUnit.SECONDS));
 }
 @Test void coolingProviderStillRunsWhenPreferredProviderStartsWaiting()throws Exception {
  var payload=new ObjectMapper().readTree("{\"readEvidence\":\"preserve\"}");
  var firstCalls=new java.util.concurrent.atomic.AtomicInteger();
  var secondCalls=new java.util.concurrent.atomic.AtomicInteger();
  var session=ResearchFallback.session(List.of((p,progress)->{
   if(firstCalls.incrementAndGet()==1)progress.accept(new AnalysisModels.AiProgress("rate_wait",0,1,99999));
   assertEquals(payload,p);return p;
  },(p,progress)->{
   if(secondCalls.incrementAndGet()>1)progress.accept(new AnalysisModels.AiProgress("rate_wait",0,1,99999));
   return p;
  }),1000);
  assertEquals(payload,session.call(payload,p->{}));
  assertEquals(payload,session.call(payload,p->{}));
  assertEquals(2,firstCalls.get());assertEquals(2,secondCalls.get());
 }
 @Test void hedgedProviderCanWinWhileFirstIsStillRunning()throws Exception {
  var payload=new ObjectMapper().createObjectNode();var alternativeStarted=new java.util.concurrent.CountDownLatch(1);
  var cancelled=new java.util.concurrent.CountDownLatch(1);
  var session=ResearchFallback.session(List.of((p,progress)->{
   try{assertTrue(alternativeStarted.await(800,java.util.concurrent.TimeUnit.MILLISECONDS));Thread.sleep(5000);return p;}
   catch(InterruptedException e){cancelled.countDown();throw e;}
  },(p,progress)->{alternativeStarted.countDown();return p;}),1000);
  assertEquals(payload,session.call(payload,p->{}));assertTrue(cancelled.await(1,java.util.concurrent.TimeUnit.SECONDS));
 }
 @Test void allWaitingIsBoundedAndDoesNotLeakInternalSwitchSignal() {
  var session=ResearchFallback.session(List.of((p,progress)->{progress.accept(new AnalysisModels.AiProgress("rate_wait",0,1,99999));return p;}),100);
  var failure=assertThrows(ApiFailure.class,()->session.call(new ObjectMapper().createObjectNode(),p->{}));
  assertEquals("research_providers_unavailable",failure.code);
 }
}
