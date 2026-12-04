package com.techdocs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Seguridad de punta a punta: autenticación, sesión, CSRF, cabeceras, CORS y límites. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.rate-limit.login-per-minute=5")
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    private static final String DOCUMENTS = "/api/v1/documents";
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String ME = "/api/v1/auth/me";
    private static final String ALLOWED_ORIGIN = "http://localhost:4200";
    private static final String LOGIN_BODY = "{\"apiKey\":\"" + TestData.API_KEY + "\"}";

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        EmbeddedMongoSupport.register(registry);
    }

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private TestRestTemplate rest;

    @Test
    @DisplayName("Sin credenciales todas las rutas de la API responden 401 con formato de error estándar")
    void rejectsAnonymousRequests() throws Exception {
        mockMvc.perform(get(DOCUMENTS))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Credenciales inválidas o ausentes"));
        mockMvc.perform(get(DOCUMENTS + "/search").param("q", "x")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/events")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(ME)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Una API key incorrecta responde 401 y una correcta permite el acceso")
    void validatesApiKeyHeader() throws Exception {
        mockMvc.perform(get(DOCUMENTS).header("X-API-Key", "clave-incorrecta")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(DOCUMENTS).header("X-API-Key", TestData.API_KEY)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("El health check es público")
    void healthIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Propaga el Correlation-ID recibido y genera uno cuando no viene o es inválido")
    void handlesCorrelationId() throws Exception {
        mockMvc.perform(get("/actuator/health").header("X-Correlation-Id", "abc-123"))
                .andExpect(header().string("X-Correlation-Id", "abc-123"));
        MvcResult generated = mockMvc.perform(get("/actuator/health").header("X-Correlation-Id", "<script>")).andReturn();

        assertThat(generated.getResponse().getHeader("X-Correlation-Id")).matches("[0-9a-f\\-]{36}");
    }

    @Test
    @DisplayName("Las respuestas incluyen cabeceras de seguridad")
    void addsSecurityHeaders() throws Exception {
        mockMvc.perform(get("/actuator/health").secure(true))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'"))
                .andExpect(header().exists("Strict-Transport-Security"))
                .andExpect(header().exists("Permissions-Policy"));
    }

    @Test
    @DisplayName("El login exige la cabecera anti-CSRF")
    void loginRequiresCsrfHeader() throws Exception {
        mockMvc.perform(post(LOGIN).contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Login con clave incorrecta responde 401 genérico")
    void loginWithWrongKeyFails() throws Exception {
        mockMvc.perform(post(LOGIN).header("X-Requested-With", "XMLHttpRequest")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apiKey\":\"incorrecta\"}")
                        .with(request -> {
                            request.setRemoteAddr("10.1.1.1");
                            return request;
                        }))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Credenciales inválidas o ausentes"));
    }

    @Test
    @DisplayName("Login sin clave responde 400")
    void loginWithoutKeyIsBadRequest() throws Exception {
        mockMvc.perform(post(LOGIN).header("X-Requested-With", "XMLHttpRequest")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"apiKey\":\"\"}")
                        .with(request -> {
                            request.setRemoteAddr("10.2.2.2");
                            return request;
                        }))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Con sesión, las operaciones que cambian estado exigen la cabecera anti-CSRF")
    void sessionWritesRequireCsrfHeader() throws Exception {
        MockHttpSession session = loginWithMockMvc("10.3.3.3");
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "hola".getBytes(StandardCharsets.UTF_8));
        MockMultipartFile metadata = new MockMultipartFile("metadata", "", "application/json",
                "{\"title\":\"t\",\"author\":\"a\",\"category\":\"c\",\"version\":\"1\"}".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get(ME).session(session)).andExpect(status().isNoContent());
        mockMvc.perform(multipart(DOCUMENTS).file(file).file(metadata).session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("La sesión se entrega en una cookie HttpOnly SameSite=Strict, funciona y se invalida al salir")
    void sessionCookieLifecycle() {
        HttpHeaders loginHeaders = jsonHeaders();
        ResponseEntity<Void> login = rest.exchange(LOGIN, HttpMethod.POST, new HttpEntity<>(LOGIN_BODY, loginHeaders), Void.class);

        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        String setCookie = login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).startsWith("TECHDOCS_SESSION=").contains("HttpOnly").contains("SameSite=Strict");
        String cookie = setCookie.substring(0, setCookie.indexOf(';'));

        assertThat(withCookie(ME, HttpMethod.GET, cookie).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(withCookie("/api/v1/auth/logout", HttpMethod.POST, cookie).getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(withCookie(ME, HttpMethod.GET, cookie).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("El login se bloquea con 429 tras demasiados intentos desde la misma IP")
    void loginIsRateLimited() throws Exception {
        MvcResult last = null;
        for (int i = 0; i < 6; i++) {
            last = mockMvc.perform(post(LOGIN).header("X-Requested-With", "XMLHttpRequest")
                            .contentType(MediaType.APPLICATION_JSON).content("{\"apiKey\":\"incorrecta\"}")
                            .with(request -> {
                                request.setRemoteAddr("10.9.9.9");
                                return request;
                            }))
                    .andReturn();
        }

        assertThat(last.getResponse().getStatus()).isEqualTo(429);
        assertThat(last.getResponse().getHeader("Retry-After")).isEqualTo("60");
    }

    @Test
    @DisplayName("CORS acepta el origen configurado con credenciales y rechaza otros")
    void corsIsRestricted() throws Exception {
        mockMvc.perform(options(DOCUMENTS).header("Origin", ALLOWED_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "x-requested-with,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", ALLOWED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        mockMvc.perform(options(DOCUMENTS).header("Origin", "http://sitio-malicioso.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private MockHttpSession loginWithMockMvc(String remoteAddr) throws Exception {
        MvcResult result = mockMvc.perform(post(LOGIN).header("X-Requested-With", "XMLHttpRequest")
                        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY)
                        .with(request -> {
                            request.setRemoteAddr(remoteAddr);
                            return request;
                        }))
                .andExpect(status().isNoContent())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private HttpHeaders jsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Requested-With", "XMLHttpRequest");
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        return headers;
    }

    private ResponseEntity<String> withCookie(String path, HttpMethod method, String cookie) {
        HttpHeaders headers = jsonHeaders();
        headers.set(HttpHeaders.COOKIE, cookie);
        return rest.exchange(path, method, new HttpEntity<>(headers), String.class);
    }
}
