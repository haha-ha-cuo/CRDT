package com.crdtsever.user.api.dto;

public record UserLogin(String accessToken, UserProfile user) {}
