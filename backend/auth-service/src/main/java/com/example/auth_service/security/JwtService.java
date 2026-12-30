package com.example.auth_service.security;


import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;

import java.util.Date;
import java.util.function.Function;

import com.example.auth_service.entity.User;

@Service
public class JwtService {

    private final SecretKey signingKey;

    private final long accessTokenExpiration;

    private final long refreshTokenExpiration;

    public JwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.access-expiration}") long accessTokenExpiration,
            @Value("${jwt.refresh-expiration}") long refreshTokenExpiration) {

        byte[] keyBytes = Decoders.BASE64.decode(secret);

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);

        this.accessTokenExpiration = accessTokenExpiration;
        this.refreshTokenExpiration = refreshTokenExpiration;
    }

    // Generate Access Token
    public String generateAccessToken(User user) {

        return generateToken(user, "ACCESS", accessTokenExpiration);
    }

    // Generate Refresh Token
    public String generateRefreshToken(User user) {

        return generateToken(user, "REFRESH", refreshTokenExpiration);
    }

    // Common token generation method
    private String generateToken(
            User user,
            String tokenType,
            long expiration) {

        long currentTime = System.currentTimeMillis();

        return Jwts.builder()

                .subject(user.getEmail())

                .claim("userId", user.getId())

                .claim("role", user.getRole().name())

                .claim("tokenType", tokenType)

                .issuedAt(new Date(currentTime))

                .expiration(new Date(currentTime + expiration))

                .signWith(signingKey, Jwts.SIG.HS256)

                .compact();
    }

    // Extract all claims
    public Claims extractAllClaims(String token) {

        return Jwts.parser()

                .verifyWith(signingKey)

                .build()

                .parseSignedClaims(token)

                .getPayload();
    }

    // Extract email
    public String extractEmail(String token) {

        return extractClaim(token, Claims::getSubject);
    }

    // Extract role
    public String extractRole(String token) {

        return extractAllClaims(token)
                .get("role", String.class);
    }

    // Extract user ID
    public Long extractUserId(String token) {

        return extractAllClaims(token)
                .get("userId", Long.class);
    }

    // Extract token type
    public String extractTokenType(String token) {

        return extractAllClaims(token)
                .get("tokenType", String.class);
    }

    // Extract expiration date
    public Date extractExpiration(String token) {

        return extractClaim(token, Claims::getExpiration);
    }

    // Generic claim extraction
    public <T> T extractClaim(
            String token,
            Function<Claims, T> claimsResolver) {

        Claims claims = extractAllClaims(token);

        return claimsResolver.apply(claims);
    }

    // Validate access token against the user
    public boolean isTokenValid(String token, User user) {

        try {

            Claims claims = extractAllClaims(token);

            String email = claims.getSubject();

            String tokenType = claims.get("tokenType", String.class);

            boolean isEmailMatching =
                    email != null && email.equals(user.getEmail());

            boolean isAccessToken =
                    "ACCESS".equals(tokenType);

            boolean isNotExpired =
                    claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());

            return isEmailMatching
                    && isAccessToken
                    && isNotExpired;

        } catch (JwtException | IllegalArgumentException exception) {

            return false;
        }
    }


public boolean isRefreshTokenValid(String token, User user) {

    try {
        Claims claims = extractAllClaims(token);

        String email = claims.getSubject();
        String tokenType = claims.get("tokenType", String.class);

        Number tokenUserId = claims.get("userId", Number.class);

        boolean isEmailMatching =
                email != null && email.equals(user.getEmail());

        boolean isUserIdMatching =
                tokenUserId != null
                && tokenUserId.longValue() == user.getId();

        boolean isRefreshToken =
                "REFRESH".equals(tokenType);

        boolean isNotExpired =
                claims.getExpiration() != null
                && claims.getExpiration().after(new Date());

        return isEmailMatching
                && isUserIdMatching
                && isRefreshToken
                && isNotExpired;

    } catch (JwtException | IllegalArgumentException exception) {
        return false;
    }
}


    // Check whether token is an access token
    public boolean isAccessToken(String token) {

        try {

            return "ACCESS".equals(extractTokenType(token));

        } catch (JwtException | IllegalArgumentException exception) {

            return false;
        }
    }

    // Check whether token is a refresh token
    public boolean isRefreshToken(String token) {

        try {

            return "REFRESH".equals(extractTokenType(token));

        } catch (JwtException | IllegalArgumentException exception) {

            return false;
        }
    }
}
