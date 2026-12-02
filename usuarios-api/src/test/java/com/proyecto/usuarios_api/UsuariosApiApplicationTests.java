package com.proyecto.usuarios_api;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UsuariosApiApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private OAuth2TokenValidator<Jwt> jwtTokenValidator;

	@Test
	void contextLoads() {
	}

	@Test
	void jwtValidatorAcceptsExpectedIssuerAudienceAndTenant() {
		assertFalse(jwtTokenValidator.validate(testJwt(
				"https://sts.windows.net/3d34c60d-60a5-424c-807b-ded4f4d3324d/",
				"api://ca33f7d2-685b-4cb6-a493-23c00f097675",
				"3d34c60d-60a5-424c-807b-ded4f4d3324d")).hasErrors());
	}

	@Test
	void jwtValidatorRejectsUnexpectedAudienceAndTenant() {
		assertTrue(jwtTokenValidator.validate(testJwt(
				"https://sts.windows.net/3d34c60d-60a5-424c-807b-ded4f4d3324d/",
				"api://another-api",
				"3d34c60d-60a5-424c-807b-ded4f4d3324d")).hasErrors());
		assertTrue(jwtTokenValidator.validate(testJwt(
				"https://sts.windows.net/3d34c60d-60a5-424c-807b-ded4f4d3324d/",
				"api://ca33f7d2-685b-4cb6-a493-23c00f097675",
				"another-tenant")).hasErrors());
		assertTrue(jwtTokenValidator.validate(testJwt(
				"https://login.microsoftonline.com/3d34c60d-60a5-424c-807b-ded4f4d3324d/v2.0",
				"api://ca33f7d2-685b-4cb6-a493-23c00f097675",
				"3d34c60d-60a5-424c-807b-ded4f4d3324d")).hasErrors());
	}

	@Test
	void usuarioRoutesRequireAuthenticationButNotRolesOrScopes() throws Exception {
		mockMvc.perform(get("/api/v1/usuarios"))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/v1/usuarios").with(jwt()))
				.andExpect(status().isOk());
	}

	@Test
	void corsPreflightIsAllowedWithoutAuthentication() throws Exception {
		mockMvc.perform(options("/api/v1/usuarios")
						.header("Origin", "http://localhost:5173")
						.header("Access-Control-Request-Method", "GET")
						.header("Access-Control-Request-Headers", "authorization,content-type"))
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
				.andExpect(header().string("Access-Control-Allow-Credentials", "true"))
				.andExpect(header().string("Access-Control-Allow-Methods", allOf(
						containsString("GET"),
						containsString("POST"),
						containsString("PUT"),
						containsString("DELETE"),
						containsString("OPTIONS"))))
				.andExpect(header().string("Access-Control-Allow-Headers", allOf(
						containsStringIgnoringCase("Authorization"),
						containsStringIgnoringCase("Content-Type"))));
	}

	private Jwt testJwt(String issuer, String audience, String tenantId) {
		Instant now = Instant.now();
		return Jwt.withTokenValue("test-token")
				.header("alg", "RS256")
				.issuer(issuer)
				.audience(List.of(audience))
				.issuedAt(now.minusSeconds(1))
				.expiresAt(now.plusSeconds(60))
				.claim("tid", tenantId)
				.build();
	}
}
