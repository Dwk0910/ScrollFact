package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class ResearchRequestOrderTest {
    private final ObjectMapper m=new ObjectMapper();
    private ObjectNode request(String payload,String required) throws Exception {
        var root=m.createObjectNode();
        root.putObject("systemInstruction").put("text","  원문 순서를 유지\n");
        root.putArray("contents").addObject().putArray("parts").addObject().put("text",payload);
        root.putObject("generationConfig").set("responseJsonSchema",m.readTree("{\"type\":\"object\",\"required\":"+required+",\"properties\":{\"z\":{\"type\":\"string\"},\"a\":{\"type\":\"string\"}}}"));
        return root;
    }
    @Test void equivalentKeyOrdersProduceIdenticalBytesButSourceOrderAndWhitespaceStayExact() throws Exception {
        var a=request("{\"z\":1,\"passages\":[{\"text\":\"  첫째\\r\\n둘째  \",\"id\":\"b\"},{\"id\":\"a\",\"text\":\"마지막\"}],\"required\":[\"z\",\"a\"]}","[\"z\",\"a\"]");
        var b=request("{\"required\":[\"z\",\"a\"],\"passages\":[{\"id\":\"b\",\"text\":\"  첫째\\r\\n둘째  \"},{\"text\":\"마지막\",\"id\":\"a\"}],\"z\":1}","[\"a\",\"z\"]");
        var bytes=ResearchRequestOrder.normalize(m.writeValueAsBytes(a),m);
        assertThat(bytes).isEqualTo(ResearchRequestOrder.normalize(m.writeValueAsBytes(b),m));
        assertThat(bytes).isEqualTo(ResearchRequestOrder.normalize(bytes,m));
        var result=m.readTree(bytes);
        assertThat(result.path("systemInstruction")).isEqualTo(a.path("systemInstruction"));
        assertThat(m.readTree(result.at("/contents/0/parts/0/text").asText()))
            .isEqualTo(m.readTree(a.at("/contents/0/parts/0/text").asText()));
        var payload=m.readTree(b.at("/contents/0/parts/0/text").asText());
        ((ArrayNode)payload.path("passages")).remove(0);
        ((ObjectNode)b.at("/contents/0/parts/0")).put("text",m.writeValueAsString(payload));
        assertThat(bytes).isNotEqualTo(ResearchRequestOrder.normalize(m.writeValueAsBytes(b),m));
    }
    @Test void enumAndOrdinaryArrayOrdersAreNotSorted() throws Exception {
        var root=request("{\"values\":[3,1,2]}","[]");
        ((ObjectNode)root.at("/generationConfig/responseJsonSchema/properties/z")).set("enum",m.readTree("[\"z\",\"a\"]"));
        var result=m.readTree(ResearchRequestOrder.normalize(m.writeValueAsBytes(root),m));
        assertThat(result.at("/generationConfig/responseJsonSchema/properties/z/enum")).isEqualTo(m.readTree("[\"z\",\"a\"]"));
    }
}
