package com.project2.security;

import com.project2.model.Role;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        
        // Get the role the user is trying to log in as (from a hidden input field)
        String expectedRole = request.getParameter("loginRole");
        
        if (expectedRole != null && !expectedRole.isEmpty()) {
            boolean hasRequiredRole = false;
            String userRole = "";
            for (GrantedAuthority auth : authentication.getAuthorities()) {
                userRole = auth.getAuthority(); // typically "ROLE_CLIENT", "ROLE_FREELANCER"
                if (userRole.equals("ROLE_" + expectedRole.toUpperCase())) {
                    hasRequiredRole = true;
                    break;
                }
            }

            // If they don't have the correct role for this portal, log them out automatically
            if (!hasRequiredRole) {
                request.getSession().invalidate();
                response.sendRedirect("/login/" + expectedRole.toLowerCase() + "?error=role_mismatch");
                return;
            }
        }

        // Determine redirect generic url based on their actual role
        String redirectUrl = "/dashboard"; // Fallback/default logic could be handled perfectly by HomeController though
        
        response.sendRedirect(redirectUrl);
    }
}
