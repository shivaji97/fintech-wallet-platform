package com.example.auth_service.service;


import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.auth_service.dto.AuthResponse;
import com.example.auth_service.dto.RegisterRequest;
import com.example.auth_service.dto.LoginRequest;
import com.example.auth_service.dto.RefreshTokenRequest;
import com.example.auth_service.entity.RefreshToken;
import com.example.auth_service.entity.Role;
import com.example.auth_service.entity.User;
import com.example.auth_service.repository.RefreshTokenRepository;
import com.example.auth_service.repository.UserRepository;
import com.example.auth_service.security.JwtService;


@Service
public class AuthService {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;

    private final long refreshTokenExpiration;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            @Value("${jwt.refresh-expiration}")
            long refreshTokenExpiration) {

        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    // 1. Register new user
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalStateException("Email already in use");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setFullName(request.getFullName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(Role.USER);
        user.setEnabled(true); // Set the user as enabled by default

        // Save the user to the database
        User savedUser = userRepository.save(user);


        return createAuthResponse(savedUser);
    }

    // 2. Login existing user
    @Transactional
    public AuthResponse login(LoginRequest request) {

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid Credentials"));

                if (!user.isEnabled()) {
                    throw new IllegalArgumentException("User account is disabled");
                }

        return createAuthResponse(user);
    }

     // 3. Refresh access token and rotate refresh token
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {

        String rawToken = request.getRefreshToken();

        // Find refresh token using its SHA-256 hash
        String tokenHash = hashToken(rawToken);

        RefreshToken storedToken = refreshTokenRepository
                .findByTokenHash(tokenHash)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Invalid refresh token"));

        if (storedToken.isRevoked()
                || !storedToken.getExpireAt().isAfter(Instant.now())) {

            throw new IllegalArgumentException(
                    "Refresh token is expired or revoked");
        }

        User user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));

        if (!user.isEnabled()
        || !jwtService.isRefreshTokenValid(rawToken, user)) {

    throw new IllegalArgumentException(
            "Invalid refresh token");
}

        // Revoke previous refresh token
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        // Generate and persist new token pair
        return createAuthResponse(user);
    }

     // 4. Generate tokens and persist refresh token hash
    private AuthResponse createAuthResponse(User user) {

        String accessToken =
                jwtService.generateAccessToken(user);

        String refreshToken =
                jwtService.generateRefreshToken(user);

        RefreshToken refreshTokenEntity = new RefreshToken();

        refreshTokenEntity.setTokenHash(hashToken(refreshToken));
        refreshTokenEntity.setUserId(user.getId());

        refreshTokenEntity.setExpireAt(
                Instant.now().plusMillis(refreshTokenExpiration)
        );

        refreshTokenEntity.setRevoked(false);

        refreshTokenRepository.save(refreshTokenEntity);

        return new AuthResponse(
        accessToken,
        refreshToken,
        user.getRole().name(),
        user.getId(),
        user.getEmail(),
        user.isEnabled(),
        user.getCreatedAt()
        );
    }

    // 5. SHA-256 hashing of refresh token
    private String hashToken(String token) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Unable to hash refresh token", exception);
        }
    }

}
