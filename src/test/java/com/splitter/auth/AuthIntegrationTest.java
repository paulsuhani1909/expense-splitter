package com.splitter.auth;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    RefreshTokenRepository refreshTokenRows;

    private MvcResult signup(String name, String email, String password) throws Exception {
        String body = """
                {"name":"%s","email":"%s","password":"%s"}""".formatted(name, email, password);
        return mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andReturn();
    }

    @Test
    void signupReturnsTokensAndUser() throws Exception {
        String body = """
                {"name":"Asha","email":"Asha@Example.com","password":"password123"}""";
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", notNullValue()))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=")))
                .andExpect(jsonPath("$.user.email").value("asha@example.com"))
                .andExpect(jsonPath("$.user.name").value("Asha"));
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        signup("Ben", "ben@example.com", "password123");
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ben 2","email":"BEN@example.com","password":"password123"}"""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void invalidSignupReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"","email":"not-an-email","password":"short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.email", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.password", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()));
    }

    @Test
    void loginWithWrongPasswordIsUnauthorized() throws Exception {
        signup("Cara", "cara@example.com", "password123");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"cara@example.com","password":"wrong-password"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void repeatedWrongPasswordsLockLoginEvenForTheRightPassword() throws Exception {
        signup("Fay", "fay@example.com", "password123");
        String wrong = """
                {"email":"fay@example.com","password":"wrong-password"}""";

        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                    .andExpect(status().isUnauthorized());
        }

        // Sixth attempt is refused, and so is the correct password while locked.
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content(wrong))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().exists("Retry-After"));
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"fay@example.com","password":"password123"}"""))
                .andExpect(status().isTooManyRequests());

        // Other accounts are unaffected.
        signup("Gus", "gus@example.com", "password123");
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"gus@example.com","password":"password123"}"""))
                .andExpect(status().isOk());
    }

    @Test
    void protectedEndpointNeedsToken() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void accessTokenOpensProfileAndUpiIdCanBeUpdated() throws Exception {
        MvcResult res = signup("Dev", "dev@example.com", "password123");
        String access = JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");

        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("dev@example.com"));

        mvc.perform(patch("/api/v1/users/me").header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"upiId":"dev@okbank"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upiId").value("dev@okbank"));

        mvc.perform(patch("/api/v1/users/me").header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"upiId":"bad upi id"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.upiId", notNullValue()));
    }

    @Test
    void refreshTokenIssuesNewTokensButCannotBeUsedAsAccessToken() throws Exception {
        MvcResult res = signup("Eli", "eli@example.com", "password123");
        String access = JsonPath.read(res.getResponse().getContentAsString(), "$.accessToken");
        String refresh = cookieOf(res);

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", refresh))
                        .header("X-Requested-With", "splitter"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", notNullValue()));

        // A refresh token must not work as an access token.
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + refresh))
                .andExpect(status().isUnauthorized());

        // An access token must not work as a refresh token.
        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(access).getResponse().getStatus());
    }

    @Test
    void refreshCookieIsHttpOnlySecureAndScopedToTheAuthPath() throws Exception {
        MvcResult res = signup("Wen", "wen@example.com", "password123");
        String setCookie = res.getResponse().getHeader("Set-Cookie");
        org.junit.jupiter.api.Assertions.assertNotNull(setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("HttpOnly"), setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("Secure"), setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("SameSite=Lax"), setCookie);
        org.junit.jupiter.api.Assertions.assertTrue(setCookie.contains("Path=/api/v1/auth"), setCookie);
    }

    @Test
    void refreshAndLogoutNeedTheRequestedWithHeader() throws Exception {
        String token = cookieOf(signup("Xia", "xia@example.com", "password123"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", token)))
                .andExpect(status().isForbidden());
        // Nothing was used up by the refused calls.
        org.junit.jupiter.api.Assertions.assertEquals(200, refresh(token).getResponse().getStatus());
    }

    @Test
    void refreshWithoutACookieIsUnauthorized() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh").header("X-Requested-With", "splitter"))
                .andExpect(status().isUnauthorized());
    }

    private String cookieOf(MvcResult result) {
        Cookie c = result.getResponse().getCookie("refresh_token");
        if (c == null) throw new AssertionError("No refresh_token cookie in the response");
        return c.getValue();
    }

    private MvcResult logout(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/logout").cookie(new Cookie("refresh_token", token))
                .header("X-Requested-With", "splitter")).andReturn();
    }

    private MvcResult refresh(String token) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", token))
                .header("X-Requested-With", "splitter")).andReturn();
    }

    @Test
    void refreshTokenCanOnlyBeUsedOnceAndGivesANewOne() throws Exception {
        String first = cookieOf(signup("Rae", "rae@example.com", "password123"));

        MvcResult rotated = refresh(first);
        org.junit.jupiter.api.Assertions.assertEquals(200, rotated.getResponse().getStatus());
        String second = cookieOf(rotated);
        org.junit.jupiter.api.Assertions.assertNotEquals(first, second);

        // The new token works.
        org.junit.jupiter.api.Assertions.assertEquals(200, refresh(second).getResponse().getStatus());
    }

    @Test
    void usingATokenTwiceWithinSecondsIsRefusedButKeepsTheSession() throws Exception {
        String first = cookieOf(signup("Sam", "sam@example.com", "password123"));
        String second = cookieOf(refresh(first));

        // Used again straight away: treated as two tabs racing, refused but nobody is logged out.
        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(first).getResponse().getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(200, refresh(second).getResponse().getStatus());
    }

    @Test
    void reusingAnOldRefreshTokenLaterEndsEverySession() throws Exception {
        String first = cookieOf(signup("Vik", "vik@example.com", "password123"));
        String second = cookieOf(refresh(first));

        // Pretend the first token was used a minute ago, so a new use looks like a stolen copy.
        String payload = new String(java.util.Base64.getUrlDecoder().decode(first.split("\\.")[1]),
                java.nio.charset.StandardCharsets.UTF_8);
        String jti = JsonPath.read(payload, "$.jti");
        RefreshToken row = refreshTokenRows.findById(jti).orElseThrow();
        row.setRevokedAt(java.time.Instant.now().minusSeconds(60));
        refreshTokenRows.save(row);

        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(first).getResponse().getStatus());
        // The legitimate newer token is revoked too.
        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(second).getResponse().getStatus());
    }

    @Test
    void logoutEndsThatSessionAndIsHarmlessToRepeat() throws Exception {
        MvcResult res = signup("Tia", "tia@example.com", "password123");
        String refresh = cookieOf(res);

        MvcResult out = logout(refresh);
        org.junit.jupiter.api.Assertions.assertEquals(204, out.getResponse().getStatus());
        org.junit.jupiter.api.Assertions.assertTrue(out.getResponse().getHeader("Set-Cookie").contains("Max-Age=0"));
        org.junit.jupiter.api.Assertions.assertEquals(204, logout(refresh).getResponse().getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(204, logout("garbage").getResponse().getStatus());

        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(refresh).getResponse().getStatus());
    }

    @Test
    void logoutEverywhereEndsAllDevicesButNeedsASignIn() throws Exception {
        MvcResult phone = signup("Uma", "uma@example.com", "password123");
        String access = JsonPath.read(phone.getResponse().getContentAsString(), "$.accessToken");
        String phoneRefresh = cookieOf(phone);
        MvcResult laptop = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"uma@example.com\",\"password\":\"password123\"}")).andReturn();
        String laptopRefresh = cookieOf(laptop);

        mvc.perform(post("/api/v1/users/me/logout-all")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/users/me/logout-all").header("Authorization", "Bearer " + access))
                .andExpect(status().isNoContent());

        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(phoneRefresh).getResponse().getStatus());
        org.junit.jupiter.api.Assertions.assertEquals(401, refresh(laptopRefresh).getResponse().getStatus());
    }

    @Test
    void swaggerUiIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("/api/v1/auth/signup")));
    }
}
