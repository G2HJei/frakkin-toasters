package xyz.zlatanov.frakkintoasters.backend.user;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.val;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.Serializable;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * What a provider's login does as it comes back: it logs its user in, or, when a logged in user asked to link it, it
 * becomes one of his logins.
 */
@Component
public class ProviderLogin implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    static final Duration LINK_VALID = Duration.ofMinutes(10);

    private static final String LINK = "frakkin.link";

    // in the HTTP session: the provider's login takes the user's place there before this class hears of it
    private record Link(UUID userId, Instant until) implements Serializable {
    }

    private final Users                     users;
    private final SecurityContextRepository contexts;
    private final Clock                     clock;

    @Autowired
    public ProviderLogin(Users users, SecurityContextRepository contexts) {
        this(users, contexts, Clock.systemUTC());
    }

    ProviderLogin(Users users, SecurityContextRepository contexts, Clock clock) {
        this.users = users;
        this.contexts = contexts;
        this.clock = clock;
    }

    /**
     * The next provider's login of this session is linked to the user, if it comes back soon: one he gave up must not
     * take the login of whoever uses the browser after him.
     */
    void linkNext(UUID userId, HttpServletRequest request) {
        request.getSession().setAttribute(LINK, new Link(userId, clock.instant().plus(LINK_VALID)));
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        val token = (OAuth2AuthenticationToken) authentication;
        val provider = token.getAuthorizedClientRegistrationId();
        val linkedTo = takeLink(request);
        if (linkedTo.isPresent()) {
            SecurityConfiguration.logIn(linkedTo.get(), request, response, contexts);
            val linked = users.link(linkedTo.get(), provider, token.getName());
            response.sendRedirect(linked ? "/settings#logins" : "/settings?error=taken#logins");
            return;
        }
        val email = LoginProviders.verifiedEmail(provider, token.getPrincipal().getAttributes());
        if (email.isEmpty()) {
            // the filter kept the provider's login in the session: nobody is logged in after all
            val empty = SecurityContextHolder.createEmptyContext();
            SecurityContextHolder.setContext(empty);
            contexts.saveContext(empty, request, response);
            response.sendRedirect("/login?error=unverified-email");
            return;
        }
        val user = users.login(provider, token.getName(), email.get(), SecurityConfiguration.defaultName());
        SecurityConfiguration.logIn(user.id(), request, response, contexts);
        // to the games, as the dev login goes
        response.sendRedirect("/play");
    }

    // e.g. the user refused at the provider; who was logged in still is
    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        response.sendRedirect(takeLink(request).isPresent() ? "/settings?error=failed#logins" : "/login?error");
    }

    private Optional<UUID> takeLink(HttpServletRequest request) {
        val session = request.getSession(false);
        if (session == null || !(session.getAttribute(LINK) instanceof Link link)) {
            return Optional.empty();
        }
        session.removeAttribute(LINK);
        return clock.instant().isBefore(link.until()) ? Optional.of(link.userId()) : Optional.empty();
    }
}
