package com.javaboard.shop.controller;

import com.javaboard.security.DatabaseUserPrincipal;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

/** The signed-in member of a shop request (the web session or the app's sign-in). */
final class ShopMember {

    private ShopMember() {
    }

    static boolean signedIn(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof DatabaseUserPrincipal;
    }

    /** The member's id, or null for a visitor. */
    static Long idOrNull(Authentication authentication) {
        return signedIn(authentication) ? id(authentication) : null;
    }

    static Long id(Authentication authentication) {
        if (signedIn(authentication) && authentication.getPrincipal() instanceof DatabaseUserPrincipal principal) {
            return principal.getUserId();
        }
        throw new AccessDeniedException("Sign in to use the cart and orders");
    }
}
