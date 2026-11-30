package sn.isep.tprest.security;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.repository.UserRepository;

/**
 * Lit « Authorization: Bearer &lt;token&gt; », vérifie le JWT puis charge le compte en base.
 * <p>
 * Le rôle appliqué est le rôle ACTUEL en base (pas celui du moment de l'émission) :
 * un compte supprimé donne 401, un compte rétrogradé perd ADMIN dès la requête suivante.
 * Le contexte de sécurité est vidé en fin de requête : aucune session serveur.
 * <p>
 * Si le token est absent ou refusé, la requête continue sans authentification : les routes
 * publiques restent accessibles et les routes protégées répondent 401 (JsonAuthenticationEntryPoint).
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Attribut de requête portant la raison du refus, reprise dans le message 401. */
    public static final String AUTH_ERROR_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".error";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            chain.doFilter(request, response);
            return;
        }
        if (!header.startsWith(BEARER_PREFIX)) {
            reject(request, "En-tête Authorization invalide : format attendu « Bearer <token> »");
            chain.doFilter(request, response);
            return;
        }

        Optional<Long> userId = jwtService.parseUserId(header.substring(BEARER_PREFIX.length()).strip());
        if (userId.isEmpty()) {
            reject(request, "Token invalide ou expiré");
            chain.doFilter(request, response);
            return;
        }
        Optional<User> account = users.findById(userId.get());
        if (account.isEmpty()) {
            reject(request, "Le compte associé à ce token n'existe plus");
            chain.doFilter(request, response);
            return;
        }

        User user = account.get();
        AuthenticatedUser principal = new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority(user.getRole().authority())));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        try {
            chain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static void reject(HttpServletRequest request, String reason) {
        SecurityContextHolder.clearContext();
        request.setAttribute(AUTH_ERROR_ATTRIBUTE, reason);
    }
}
