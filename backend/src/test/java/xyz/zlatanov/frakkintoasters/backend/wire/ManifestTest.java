package xyz.zlatanov.frakkintoasters.backend.wire;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import xyz.zlatanov.frakkintoasters.backend.TestcontainersConfiguration;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

// On a real server: Tomcat names the type, which MockMvc doesn't run. A browser may take a manifest only as JSON.
@SpringBootTest(webEnvironment = RANDOM_PORT)
@ActiveProfiles("dev")
@Import(TestcontainersConfiguration.class)
class ManifestTest {

    @LocalServerPort
    int port;

    @Test
    void theInstalledAppsManifestHasItsType() throws Exception {
        val response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/manifest.webmanifest")).build(), BodyHandlers.discarding());

        assertEquals(200, response.statusCode());
        assertEquals("application/manifest+json", response.headers().firstValue("Content-Type").orElse(null));
        // a redeploy may change it
        assertEquals("no-cache", response.headers().firstValue("Cache-Control").orElse(null));
    }
}
