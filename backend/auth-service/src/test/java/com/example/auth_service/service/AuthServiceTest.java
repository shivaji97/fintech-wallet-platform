package com.example.auth_service.service;


import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.auth_service.dto.AuthResponse;
import com.example.auth_service.dto.LoginRequest;
import com.example.auth_service.dto.RefreshTokenRequest;
import com.example.auth_service.dto.RegisterRequest;
import com.example.auth_service.entity.RefreshToken;
import com.example.auth_service.entity.Role;
import com.example.auth_service.entity.User;
import com.example.auth_service.repository.RefreshTokenRepository;
import com.example.auth_service.repository.UserRepository;
import com.example.auth_service.security.JwtService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    private User testUser;

    @BeforeEach
    void setUp() {

        // First create the AuthService object
        authService = new AuthService(
            userRepository,
            refreshTokenRepository,
            passwordEncoder,
            authenticationManager,
            jwtService,
            604800000L
    );

    testUser = new User();
testUser.setId(1L);
testUser.setFullName("Rahul Sharma");
testUser.setEmail("rahul@gmail.com");
testUser.setPassword("encodedPassword");
testUser.setRole(Role.USER);
testUser.setEnabled(true);

        // Then set the refresh token expiration
        ReflectionTestUtils.setField(
                authService,
                "refreshTokenExpiration",
                604800000L
        );
    }

    // Test 1: Successful registration
    @Test
    void register_shouldCreateUserAndReturnTokens() {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Rahul Sharma");
        request.setEmail("rahul@gmail.com");
        request.setPassword("Rahul@123");

        when(userRepository.existsByEmail("rahul@gmail.com"))
                .thenReturn(false);

        when(passwordEncoder.encode("Rahul@123"))
                .thenReturn("encodedPassword");

        when(userRepository.save(any(User.class)))
        .thenAnswer(invocation -> {
            User savedUser = invocation.getArgument(0);
            savedUser.setId(1L);
            return savedUser;
        });

        when(jwtService.generateAccessToken(any(User.class)))
        .thenReturn("mock-access-token");

when(jwtService.generateRefreshToken(any(User.class)))
        .thenReturn("mock-refresh-token");

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("mock-access-token", response.getAccessToken());
        assertEquals("mock-refresh-token", response.getRefreshToken());
        assertEquals("rahul@gmail.com", response.getEmail());

        verify(passwordEncoder).encode("Rahul@123");
        verify(userRepository).save(any(User.class));
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    // Test 2: Duplicate email registration
    @Test
    void register_shouldRejectDuplicateEmail() {

        RegisterRequest request = new RegisterRequest();
        request.setFullName("Rahul Sharma");
        request.setEmail("rahul@gmail.com");
        request.setPassword("Rahul@123");

        when(userRepository.existsByEmail("rahul@gmail.com"))
                .thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> authService.register(request)
        );

        verify(userRepository, never()).save(any(User.class));
    }

    // Test 3: Successful login
    @Test
    void login_shouldAuthenticateAndReturnTokens() {

        LoginRequest request = new LoginRequest();
        request.setEmail("rahul@gmail.com");
        request.setPassword("Rahul@123");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(
                        new UsernamePasswordAuthenticationToken(
                                "rahul@gmail.com",
                                null
                        )
                );

        when(userRepository.findByEmail("rahul@gmail.com"))
                .thenReturn(Optional.of(testUser));

        when(jwtService.generateAccessToken(testUser))
                .thenReturn("new-access-token");

        when(jwtService.generateRefreshToken(testUser))
                .thenReturn("new-refresh-token");

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("new-access-token", response.getAccessToken());
        assertEquals("new-refresh-token", response.getRefreshToken());

        verify(authenticationManager).authenticate(
                any(UsernamePasswordAuthenticationToken.class)
        );
    }

    // Test 4: Login with incorrect credentials
    @Test
    void login_shouldRejectInvalidCredentials() {

        LoginRequest request = new LoginRequest();
        request.setEmail("rahul@gmail.com");
        request.setPassword("WrongPassword");

        when(authenticationManager.authenticate(
                any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Invalid credentials"));

        assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        verify(userRepository, never()).findByEmail(anyString());
    }

    // Test 5: Successful refresh-token rotation

@Test
void refreshToken_shouldRevokeOldTokenAndGenerateNewPair() {

    String oldRefreshToken = "old-refresh-token";

    RefreshTokenRequest request = new RefreshTokenRequest();
    request.setRefreshToken(oldRefreshToken);

    String tokenHash = hashTokenForTest(oldRefreshToken);

    RefreshToken storedToken = new RefreshToken();
    storedToken.setId(10L);
    storedToken.setTokenHash(tokenHash);
    storedToken.setUserId(1L);
    storedToken.setExpireAt(Instant.now().plusSeconds(3600));
    storedToken.setRevoked(false);

    when(refreshTokenRepository.findByTokenHash(tokenHash))
            .thenReturn(Optional.of(storedToken));

    when(userRepository.findById(1L))
            .thenReturn(Optional.of(testUser));

    when(jwtService.isRefreshTokenValid(oldRefreshToken, testUser))
            .thenReturn(true);

    when(jwtService.generateAccessToken(testUser))
            .thenReturn("rotated-access-token");

    when(jwtService.generateRefreshToken(testUser))
            .thenReturn("rotated-refresh-token");

    when(refreshTokenRepository.save(any(RefreshToken.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

    AuthResponse response = authService.refreshToken(request);

    assertNotNull(response);
    assertEquals("rotated-access-token", response.getAccessToken());
    assertEquals("rotated-refresh-token", response.getRefreshToken());

    // Verify old refresh token was revoked
    assertTrue(storedToken.isRevoked());

    // Old token revoked + new token saved
    verify(refreshTokenRepository, times(2))
            .save(any(RefreshToken.class));
}

    // Test 6: Reuse of an already-revoked refresh token
    @Test
    void refreshToken_shouldRejectRevokedToken() {

        String oldRefreshToken = "old-refresh-token";

        RefreshTokenRequest request = new RefreshTokenRequest();
        request.setRefreshToken(oldRefreshToken);

        String tokenHash = hashTokenForTest(oldRefreshToken);

        RefreshToken storedToken = new RefreshToken();
        storedToken.setTokenHash(tokenHash);
        storedToken.setUserId(1L);
        storedToken.setExpireAt(Instant.now().plusSeconds(3600));
        storedToken.setRevoked(true);

        when(refreshTokenRepository.findByTokenHash(tokenHash))
                .thenReturn(Optional.of(storedToken));

        assertThrows(
                IllegalArgumentException.class,
                () -> authService.refreshToken(request)
        );

        verify(userRepository, never()).findById(anyLong());
        verify(jwtService, never()).generateAccessToken(any(User.class));
    }

    // Test helper: same SHA-256 operation as AuthService
    private String hashTokenForTest(String token) {

        try {
            java.security.MessageDigest digest =
                    java.security.MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            return java.util.HexFormat.of().formatHex(hash);

        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new RuntimeException(exception);
        }
    }
}
