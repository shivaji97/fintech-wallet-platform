package com.example.auth_service.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import com.example.auth_service.entity.Role;
import com.example.auth_service.entity.User;

import static org.junit.jupiter.api.Assertions.assertFalse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = JwtService.class)
@TestPropertySource(properties = {
    "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
    "jwt.access-expiration=1",
    "jwt.refresh-expiration=10000"
})
class JwtServiceExpirationTest {

    @Autowired
    private JwtService jwtService;

    @Test
    void expiredAccessToken_shouldBeRejected() throws InterruptedException {

        User user = new User();
        user.setId(1L);
        user.setEmail("rahul@gmail.com");
        user.setRole(Role.USER);
        user.setEnabled(true);

        String token = jwtService.generateAccessToken(user);

        Thread.sleep(50);

        assertFalse(jwtService.isTokenValid(token, user));
    }
}
