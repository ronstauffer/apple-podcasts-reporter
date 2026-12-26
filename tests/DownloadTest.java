import com.apple.gbi.autoingest.util.AutoIngestClientUtil;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

// Exercise the bundled patch without opening a socket or calling Reporter.main.
class DownloadTest {
    public static void main(String[] args) throws Exception {
        for (String header : new String[]{null, "", "  ", "sample.gz"}) {
            byte[] body = {0, 1, -1, 42};
            var response = new HttpURLConnection(new URL("https://example.invalid")) {
                public void connect() { throw new AssertionError("Unexpected connection"); }
                public void disconnect() {}
                public boolean usingProxy() { return false; }
                public String getHeaderField(String key) { return "filename".equals(key) ? header : null; }
                public InputStream getInputStream() { return new ByteArrayInputStream(body); }
            };
            AutoIngestClientUtil.getFile(response);
            Path saved = Path.of(header == null || header.isBlank() ? "reporter_output.dat" : header);
            if (!Arrays.equals(body, Files.readAllBytes(saved))) {
                throw new AssertionError("Incorrect download content");
            }
            Files.delete(saved);
        }
    }
}
