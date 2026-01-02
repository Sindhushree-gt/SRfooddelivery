package com.srFoodDelivery.model;

/**
 * Central place to keep role identifiers that Spring Security will use.
 */
public final class UserRole {

    private UserRole() {
        // utility class
    }

    public static final String CUSTOMER = "CUSTOMER";
    public static final String OWNER    = "OWNER";
    public static final String CHEF     = "CHEF";
    public static final String ADMIN    = "ADMIN";
}