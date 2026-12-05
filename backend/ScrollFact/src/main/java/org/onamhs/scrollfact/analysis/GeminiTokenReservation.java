package org.onamhs.scrollfact.analysis;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;

/** Local reservation, NOT Google's tokenizer. Never interpret image base64 as text. */
final class GeminiTokenReservation {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    static long estimate(byte[] payload, long imageReservation) throws IOException {
        JsonNode request = MAPPER.readTree(payload);
        if (request == null || !request.isObject()) throw new IOException("Invalid Gemini request JSON");
        long images = 0;
        // Only real content parts qualify. Schema/example strings named inlineData remain text.
        for (var content : request.path("contents")) {
            for (var part : content.path("parts")) {
                var inline = part.path("inlineData");
                if (!inline.isMissingNode()) {
                    if (!inline.path("mimeType").asText().startsWith("image/") || !inline.path("data").isTextual())
                        throw new IOException("Unsupported Gemini inline media reservation");
                    ((ObjectNode) inline).remove("data");
                    images++;
                }
                var file = part.path("fileData");
                if (!file.isMissingNode()) {
                    if (!file.path("mimeType").asText().startsWith("image/"))
                        throw new IOException("Unsupported Gemini file media reservation");
                    images++;
                }
            }
        }
        long textBytes = MAPPER.writeValueAsBytes(request).length;
        return Math.addExact((textBytes + 2L) / 3, Math.multiplyExact(images, imageReservation));
    }
}
