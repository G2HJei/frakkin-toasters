package xyz.zlatanov.frakkintoasters.backend.notify;

import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * The pushes are on with a key pair and a subject, the address a push service reaches the site at: the site's own, if
 * none is set. The {@code dev} profile makes itself a pair at each start.
 */
@Configuration
class PushConfiguration {

    @Bean
    @Conditional(PushIsOn.class)
    PushSender pushSender(@Value("${frakkin.push.public-key:}") String publicKey,
                          @Value("${frakkin.push.private-key:}") String privateKey,
                          @Value("${frakkin.push.subject:${frakkin.site-url:}}") String subject) {
        return new WebPushSender(publicKey.isBlank() ? VapidKeys.generate() : VapidKeys.of(publicKey, privateKey), subject);
    }

    static final class PushIsOn implements Condition {

        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            val settings = context.getEnvironment();
            return settings.acceptsProfiles(Profiles.of("dev"))
                    || isSet(settings, "frakkin.push.public-key") && isSet(settings, "frakkin.push.private-key")
                    && (isSet(settings, "frakkin.push.subject") || isSet(settings, "frakkin.site-url"));
        }

        private static boolean isSet(Environment settings, String name) {
            return !settings.getProperty(name, "").isBlank();
        }
    }
}
