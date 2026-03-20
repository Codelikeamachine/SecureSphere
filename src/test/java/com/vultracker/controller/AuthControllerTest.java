package com.vultracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vultracker.dto.RegisterRequest;
import com.vultracker.model.AppUser;
import com.vultracker.model.Role;
import com.vultracker.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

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
        uniqueTimestamp = String.valueOf(System.currentTimeMillis());
    }

    @Test
    @DisplayName("Should register a viewer user")
    void testRegisterUserSuccess() throws Exception {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("testuser_" + uniqueTimestamp);
        request.setEmail("test_" + uniqueTimestamp + "@example.com");
        request.setPassword("SecurePassword123!");

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("User registered successfully"));

        AppUser savedUser = userRepository.findByUsername(request.getUsername()).orElse(null);
        assertNotNull(savedUser);
        assertEquals(Role.VIEWER, savedUser.getRole());
    }

    @Test
    @DisplayName("Should login and return access token plus refresh cookie")
    void testLoginSuccess() throws Exception {
        String username = "logintest_" + uniqueTimestamp;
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
        String username = "refresh_" + uniqueTimestamp;
        String password = "RefreshPass123!";
        register(username, "refresh_" + uniqueTimestamp + "@test.com", password);

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String cookie = login.getResponse().getHeader(HttpHeaders.SET_COOKIE);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .header(HttpHeaders.COOKIE, cookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("vt_refresh=")));
    }

    @Test
    @DisplayName("Default super admin must set password on first login")
    void testSuperAdminFirstLoginPasswordSetup() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sa\",\"password\":\"temp1234\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordSetupRequired").value(true));

        mockMvc.perform(post("/api/v1/auth/first-login-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sa\",\"password\":\"secureAdmin123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordSetupRequired").value(false))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    private void register(String username, String email, String password) throws Exception {
        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setUsername(username);
        registerRequest.setEmail(email);
        registerRequest.setPassword(password);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated());
    }
}

