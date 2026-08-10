package com.localia.api.auth.jwt;

import com.localia.api.user.entity.User;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    public String generateToken(User user) {
        // Implement your JWT token generation logic here
        return "generated-jwt-token";
    }
}
