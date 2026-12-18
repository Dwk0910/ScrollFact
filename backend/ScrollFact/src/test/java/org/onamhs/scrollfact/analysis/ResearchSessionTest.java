package org.onamhs.scrollfact.analysis;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class ResearchSessionTest {
 @Test void successfulToolTurnsDoNotConsumeTheNextTurnsRetryAllowance()throws Exception {
  var count=new AtomicInteger();var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/",exchange->{
   exchange.getRequestBody().readAllBytes();count.incrementAndGet();
   byte[] data="{\"candidates\":[{\"finishReason\":\"STOP\",\"content\":{\"parts\":[{\"text\":\"OK\"}]}}]}".getBytes(StandardCharsets.UTF_8);
   exchange.sendResponseHeaders(200,data.length);exchange.getResponseBody().write(data);exchange.close();
  });server.start();
  try{
   var mapper=new ObjectMapper();var reader=new GeminiReader("test","test",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),mapper);
   var session=reader.researchSession();
   for(int i=0;i<6;i++)assertEquals("OK",session.call(mapper.createObjectNode(),p->{}).path("candidates").get(0).path("content").path("parts").get(0).path("text").asText());
   assertEquals(6,count.get());
  }finally{server.stop(0);}
 }
}
