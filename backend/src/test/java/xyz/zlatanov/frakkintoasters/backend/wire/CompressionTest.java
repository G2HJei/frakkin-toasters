package xyz.zlatanov.frakkintoasters.backend.wire;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.zip.GZIPInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// On a real server: Tomcat's connector compresses, which MockMvc doesn't run.
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class CompressionTest {

    @LocalServerPort
    int port;

    @Test
    void aJsonAnswerGoesGzippedToABrowserThatTakesIt() throws Exception {
        val response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/schema"))
                .header("Accept-Encoding", "gzip")
                .build(), BodyHandlers.ofByteArray());

        assertEquals(200, response.statusCode());
        assertEquals("gzip", response.headers().firstValue("Content-Encoding").orElse(null));
        try (val json = new GZIPInputStream(new ByteArrayInputStream(response.body()))) {
            val unpacked = json.readAllBytes();
            assertTrue(response.body().length * 4 < unpacked.length,
                    response.body().length + " bytes gzipped, " + unpacked.length + " unpacked");
        }
    }
}
