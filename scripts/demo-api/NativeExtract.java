import java.nio.charset.StandardCharsets;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.onamhs.scrollfact.analysis.HtmlParser;

/** Calls ScrollFact's existing extractor; no provider or application context starts. */
public class NativeExtract {
    public static void main(String[] args) throws Exception {
        String html = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        var page = new HtmlParser().parseOriginal(html, args[0]);
        System.out.print(new ObjectMapper().writeValueAsString(page));
    }
}
