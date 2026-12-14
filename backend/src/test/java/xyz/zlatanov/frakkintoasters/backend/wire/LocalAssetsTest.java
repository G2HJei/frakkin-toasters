package xyz.zlatanov.frakkintoasters.backend.wire;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import xyz.zlatanov.frakkintoasters.backend.BackendTest;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.http.HttpHeaders.CACHE_CONTROL;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Serves the repository's assets/ as bootRun has it, here src/test/resources/local-assets, beside the build in
 * src/test/resources/static.
 */
@TestPropertySource(properties = "frakkin.assets-location=classpath:/local-assets")
class LocalAssetsTest extends BackendTest {

    @Autowired
    MockMvc mvc;

    @Test
    void thePagesLoadTheAssetsFromThisServer() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<meta name=\"frakkin-assets\" content=\"/frakkin-toasters-assets/\">")))
                .andExpect(content().string(not(containsString("assets.frakkintoasters.com"))));
    }

    @Test
    void anAssetIsServedFromTheRepositorysAssets() throws Exception {
        mvc.perform(get("/frakkin-toasters-assets/Board/galactica.webp"))
                .andExpect(status().isOk())
                .andExpect(header().string(CACHE_CONTROL, "no-cache"))
                .andExpect(content().contentType("image/webp"));
    }

    @Test
    void aMissingAssetIsNotFound() throws Exception {
        mvc.perform(get("/frakkin-toasters-assets/Board/pegasus.webp"))
                .andExpect(status().isNotFound());
    }
}
