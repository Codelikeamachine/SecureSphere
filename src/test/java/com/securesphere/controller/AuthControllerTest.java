package com.securesphere.controller;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.securesphere.dto.RegisterRequest;
import com.securesphere.model.AppUser;
import com.securesphere.model.Role;
import com.securesphere.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.Cookie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Auth Controller - JWT + Refresh Cookie Tests")
@Transactional
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository userRepository;

    private String uniqueTimestamp;

    @BeforeEach
    void setUp() {
        uniqueTimestamp = String.valueOf(System.currentTimeMillis() % 1_000_000L);
    }

    @Test
    @DisplayName("Should register a viewer user")
    void testRegisterUserSuccess() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("testu" + uniqueTimestamp);
        request.setEmail("test_" + uniqueTimestamp + "@example.com");
        request.setPassword("SecurePassword123!");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Account and organization created successfully."));

        AppUser savedUser = userRepository.findByUsername(request.getUsername()).orElse(null);
        assertNotNull(savedUser);
        assertEquals(Role.VIEWER, savedUser.getRole());
        assertEquals(false, savedUser.isPasswordSetupRequired());
    }

    @Test
    @DisplayName("Should login and return access token plus refresh cookie")
    void testLoginSuccess() throws Exception {
        String username = "login" + uniqueTimestamp;
        String password = "LoginPassword123!";
        register(username, "login_" + uniqueTimestamp + "@test.com", password);

        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("vt_refresh=")))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String accessToken = body.get("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/validate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.username").value(username));
    }

    @Test
    @DisplayName("Should refresh using HttpOnly cookie")
    void testRefreshSession() throws Exception {
        String username = "refr" + uniqueTimestamp;
        String password = "RefreshPass123!";
        register(username, "refresh_" + uniqueTimestamp + "@test.com", password);

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String refreshTokenValue = null;
        for (Cookie cookie : login.getResponse().getCookies()) {
            if ("vt_refresh".equals(cookie.getName())
                    && cookie.getValue() != null
                    && !cookie.getValue().isBlank()) {
                refreshTokenValue = cookie.getValue();
            }
        }

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("vt_refresh", refreshTokenValue == null ? "" : refreshTokenValue)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    @DisplayName("Password setup requires an authenticated first-login session")
    void testSuperAdminFirstLoginPasswordSetupRequiresAuthentication() throws Exception {

        mockMvc.perform(post("/api/v1/auth/first-login-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sa\",\"password\":\"secureAdmin123\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentication required"));
    }

    private void register(String username, String email, String password) throws Exception {
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(username);
        registerRequest.setEmail(email);
        registerRequest.setPassword(password);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isOk());
    }
}
