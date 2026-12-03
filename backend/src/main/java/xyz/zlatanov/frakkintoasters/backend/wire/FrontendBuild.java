package xyz.zlatanov.frakkintoasters.backend.wire;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * The build of the frontend this server serves: the id the build stamps into index.html (vite.config.ts), read once
 * from the first static location that has one, as {@link StaticResources} serves it. A page names its build when it
 * opens the game socket, and a page of another build reloads (GameSocketHandler).
 */
@Slf4j
@Component
public class FrontendBuild {

    private static final Pattern STAMP = Pattern.compile("<meta name=\"frakkin-build\" content=\"([^\"]+)\"");

    private final String id;

    public FrontendBuild(WebProperties web, ResourceLoader resources) {
        id = Arrays.stream(web.getResources().getStaticLocations())
                .map(location -> resources.getResource(location + "index.html"))
                .filter(Resource::exists)
                .findFirst()
                .map(FrontendBuild::stamp)
                .orElse(null);
        log.info("Serving frontend build {}", id);
    }

    /**
     * Whether a page of that build has to reload to get the one served now. A page that names none (the dev server's,
     * or one from before the stamp) never does, nor does any while this server serves no stamped build.
     */
    public boolean replaced(String pageBuild) {
        return pageBuild != null && id != null && !id.equals(pageBuild);
    }

    private static String stamp(Resource indexHtml) {
        try {
            val stamp = STAMP.matcher(indexHtml.getContentAsString(StandardCharsets.UTF_8));
            return stamp.find() ? stamp.group(1) : null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
