package wtf.beatrice.hubthat.update;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GiteaReleasesTest {
    @Test
    void readsOnlyTheTagAndKeepsTheLinkOnTheOfficialRepository() throws IOException {
        Response response = new Response(200, "{\"tag_name\":\"v10.1.200\",\"draft\":false,\"prerelease\":false,"
                + "\"html_url\":\"https://example.org/other\",\"body\":\"Test release\",\"assets\":[{\"name\":\"HubThat.jar\"}]}");
        String tag = GiteaReleases.fetch(response);
        assertEquals("v10.1.200", tag);
        assertEquals("https://git.beatrice.wtf/SpigotMC/HubThat/releases/tag/v10.1.200", GiteaReleases.releasePage(tag));
        assertEquals("GET", response.getRequestMethod());
        assertEquals("application/json", response.getRequestProperty("Accept"));
        assertTrue(response.getConnectTimeout() > 0);
        assertTrue(response.getReadTimeout() > 0);
        assertFalse(response.getInstanceFollowRedirects());
        assertTrue(response.disconnected);
    }

    @Test
    void handlesMissingDraftAndPrereleaseResponsesWithoutAnUpdate() throws IOException {
        assertNull(GiteaReleases.fetch(new Response(404, "not found")));
        assertNull(GiteaReleases.fetch(new Response(200, "{\"tag_name\":\"v11.0.0\",\"draft\":true}")));
        assertNull(GiteaReleases.fetch(new Response(200, "{\"tag_name\":\"v11.0.0\",\"prerelease\":true}")));
    }

    @Test
    void failsSafelyOnHttpErrorsInvalidJsonAndOversizedResponses() throws IOException {
        for (Response response : new Response[]{new Response(301, ""), new Response(503, ""),
                new Response(200, "{\"tag_name\":"), new Response(200, "{\"tag_name\":42}"), new Response(200, "{}"),
                new Response(200, "{\"tag_name\":\"v11.0.0\"} trailing input"),
                new Response(200, new byte[256 * 1024 + 1])}) {
            assertThrows(IOException.class, () -> GiteaReleases.fetch(response));
            assertTrue(response.disconnected);
        }
    }

    private static final class Response extends HttpURLConnection {
        private final int status;
        private final byte[] body;
        private boolean disconnected;

        Response(int status, String body) throws MalformedURLException {
            this(status, body.getBytes(StandardCharsets.UTF_8));
        }

        Response(int status, byte[] body) throws MalformedURLException {
            super(new URL("https://invalid.example/"));
            this.status = status;
            this.body = body;
        }

        @Override public int getResponseCode() { return status; }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(body); }
        @Override public void connect() {}
        @Override public boolean usingProxy() { return false; }
        @Override public void disconnect() { disconnected = true; }
    }
}
