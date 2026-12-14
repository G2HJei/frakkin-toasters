package xyz.zlatanov.frakkintoasters.backend.wire;

import jakarta.servlet.http.HttpServletRequest;
import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.util.DigestUtils;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.ResourceTransformerChain;
import org.springframework.web.servlet.resource.TransformedResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Serves the built frontend from the static locations in place of Spring Boot's own mapping
 * ({@code spring.web.resources.add-mappings: false}), with the caching each kind of file allows. The pages load the
 * images and rulebooks from GitHub Pages, as index.html names it, unless this server serves the repository's assets/
 * itself ({@code frakkin.assets-location}, which bootRun sets): then it names this server's path (agents/assets.md).
 */
@Configuration
public class StaticResources implements WebMvcConfigurer {

    /** Where this server serves the mirror of the assets repository, named after it. */
    static final String LOCAL_ASSETS = "/frakkin-toasters-assets/";

    private static final Pattern ASSETS_META = Pattern.compile("(<meta name=\"frakkin-assets\" content=\")[^\"]*(\")");

    private final WebProperties web;
    private final String        assetsLocation;

    public StaticResources(WebProperties web, @Value("${frakkin.assets-location:}") String assetsLocation) {
        this.web = web;
        this.assetsLocation = assetsLocation;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        val locations = web.getResources().getStaticLocations();
        // Vite names every file under assets/ by a hash of its content: a changed file is a new URL.
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(Arrays.stream(locations).map(location -> location + "assets/").toArray(String[]::new))
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
        // index.html names the assets of the build that serves it, so the browser asks every time, by the content: a
        // file in the jar has the jar's modification time, which a reproducible image (Buildpacks) fixes to 1980.
        val app = registry.addResourceHandler("/**")
                .addResourceLocations(locations)
                .setCacheControl(CacheControl.noCache())
                .setUseLastModified(false)
                .setEtagGenerator(StaticResources::contentHash);
        if (!assetsLocation.isBlank()) {
            // a file being changed keeps its name until it is done, so the browser asks every time
            registry.addResourceHandler(LOCAL_ASSETS + "**")
                    .addResourceLocations(assetsLocation.endsWith("/") ? assetsLocation : assetsLocation + "/")
                    .setCacheControl(CacheControl.noCache());
            app.resourceChain(false).addTransformer(StaticResources::localAssets);
        }
    }

    private static Resource localAssets(HttpServletRequest request, Resource resource, ResourceTransformerChain chain) throws IOException {
        val served = chain.transform(request, resource);
        if (!"index.html".equals(served.getFilename())) {
            return served;
        }
        val html = served.getContentAsString(StandardCharsets.UTF_8);
        val local = ASSETS_META.matcher(html).replaceFirst("$1" + Matcher.quoteReplacement(LOCAL_ASSETS) + "$2");
        return new TransformedResource(served, local.getBytes(StandardCharsets.UTF_8));
    }

    private static String contentHash(Resource resource) {
        try (val content = resource.getInputStream()) {
            return DigestUtils.md5DigestAsHex(content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
