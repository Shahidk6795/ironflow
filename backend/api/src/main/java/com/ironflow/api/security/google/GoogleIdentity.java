package com.ironflow.api.security.google;

/** The verified facts about a Google account that IronFlow needs from an ID token. */
public record GoogleIdentity(String subject, String email, boolean emailVerified, String name) {}
