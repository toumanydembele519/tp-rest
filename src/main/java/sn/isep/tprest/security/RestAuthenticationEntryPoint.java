package sn.isep.tprest.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import sn.isep.tprest.dto.ApiError;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

/** 401 JSON (jamais de page HTML) : token absent, invalide, expire ou compte supprime. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        Object reason = request.getAttribute(JwtAuthenticationFilter.INVALID_TOKEN_ATTRIBUTE);
        String message = reason != null ? "Authentification invalide : " + reason : "Authentification requise";
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader("WWW-Authenticate", "Bearer");
        objectMapper.writeValue(response.getOutputStream(),
                ApiError.of(HttpServletResponse.SC_UNAUTHORIZED, message, request.getRequestURI()));
    }
}
