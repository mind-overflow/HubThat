package wtf.beatrice.hubthat.update;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class GiteaReleases {
    private static final String SITE = "https://git.beatrice.wtf";
    private static final String REPO = "/SpigotMC/HubThat";
    private static final String LATEST_RELEASE = SITE + "/api/v1/repos" + REPO + "/releases/latest";
    private static final int TIMEOUT_MS = 5000;
    private static final int MAX_RESPONSE_BYTES = 256 * 1024;

    private GiteaReleases() {}

    static String latestStableTag() throws IOException {
        return fetch((HttpURLConnection) new URL(LATEST_RELEASE).openConnection());
    }

    static String releasePage(String tag) {
        // Call only with a validated numeric tag. Never display URLs or text from the API payload.
        return SITE + REPO + "/releases/tag/" + tag;
    }

    static String fetch(HttpURLConnection connection) throws IOException {
        try {
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("User-Agent", "HubThat (" + SITE + REPO + ")");

            int status = connection.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null; // No public stable release.
            if (status != HttpURLConnection.HTTP_OK) throw new IOException("Gitea returned HTTP " + status);
            if (connection.getContentLengthLong() > MAX_RESPONSE_BYTES) throw responseTooLarge();

            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream response = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                for (int read; (read = input.read(buffer)) != -1; ) {
                    if (response.size() + read > MAX_RESPONSE_BYTES) throw responseTooLarge();
                    response.write(buffer, 0, read);
                }
                return parse(new InputStreamReader(new ByteArrayInputStream(response.toByteArray()), StandardCharsets.UTF_8.newDecoder()));
            }
        } finally {
            connection.disconnect();
        }
    }

    private static String parse(Reader reader) throws IOException {
        try (JsonReader json = new JsonReader(reader)) {
            String tag = null;
            boolean draft = false;
            boolean prerelease = false;
            json.beginObject();
            while (json.hasNext()) {
                switch (json.nextName()) {
                    case "tag_name":
                        if (json.peek() != JsonToken.STRING) throw new IOException("Invalid Gitea release tag");
                        tag = json.nextString();
                        break;
                    case "draft":
                        draft = json.nextBoolean();
                        break;
                    case "prerelease":
                        prerelease = json.nextBoolean();
                        break;
                    default:
                        json.skipValue();
                }
            }
            json.endObject();
            if (tag == null || json.peek() != JsonToken.END_DOCUMENT) throw new IOException("Incomplete or invalid Gitea release response");
            return draft || prerelease ? null : tag;
        } catch (IllegalStateException e) {
            throw new IOException("Invalid Gitea release JSON", e);
        }
    }

    private static IOException responseTooLarge() {
        return new IOException("Gitea release response exceeds " + MAX_RESPONSE_BYTES + " bytes");
    }
}
