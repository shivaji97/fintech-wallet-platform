package com.example.auth_service.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.example.auth_service.entity.Role;
import com.example.auth_service.entity.User;

import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.junit.jupiter.api.BeforeEach;


@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = JwtService.class)
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.access-expiration=900000",
        "jwt.refresh-expiration=604800000"
})
class JwtServiceTest {

    @Autowired
    private JwtService jwtService;

    private User testUser;

    @BeforeEach
    void setUp() {

        testUser = new User();
        testUser.setId(1L);
        testUser.setFullName("Rahul Sharma");
        testUser.setEmail("rahul@gmail.com");
        testUser.setPassword("encodedPassword");
        testUser.setRole(Role.USER);
        testUser.setEnabled(true);
    }

    // Test 1: Generate access token
    @Test
    void generateAccessToken_shouldReturnValidToken() {

        String token = jwtService.generateAccessToken(testUser);

        assertNotNull(token);
        assertFalse(token.isBlank());

        assertEquals(
                "rahul@gmail.com",
                jwtService.extractEmail(token)
        );

        assertTrue(jwtService.isTokenValid(token, testUser));
    }

    // Test 2: Generate refresh token
    @Test
    void generateRefreshToken_shouldReturnValidRefreshToken() {

        String token = jwtService.generateRefreshToken(testUser);

        assertNotNull(token);
        assertFalse(token.isBlank());

        assertTrue(
                jwtService.isRefreshTokenValid(token, testUser)
        );
    }

    // Test 3: Refresh token must not work as an access token
    @Test
    void refreshToken_shouldNotBeAcceptedAsAccessToken() {

        String refreshToken =
                jwtService.generateRefreshToken(testUser);

        assertFalse(
                jwtService.isTokenValid(refreshToken, testUser)
        );

        assertTrue(
                jwtService.isRefreshTokenValid(refreshToken, testUser)
        );
    }

    // Test 4: Invalid token should be rejected
    @Test
    void invalidToken_shouldReturnFalse() {

        String invalidToken = "this-is-not-a-valid-jwt";

        assertFalse(
                jwtService.isTokenValid(invalidToken, testUser)
        );
    }

    // Test 5: Token belonging to another user should be rejected
    @Test
    void tokenForDifferentUser_shouldBeRejected() {

        String token = jwtService.generateAccessToken(testUser);

        User anotherUser = new User();
        anotherUser.setId(2L);
        anotherUser.setEmail("another@gmail.com");
        anotherUser.setRole(Role.USER);
        anotherUser.setEnabled(true);

        assertFalse(
                jwtService.isTokenValid(token, anotherUser)
        );
    }
}
