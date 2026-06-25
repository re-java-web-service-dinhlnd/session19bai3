package com.session19_bai3.exception;

public class TokenRefreshException extends RuntimeException {

    public TokenRefreshException(String token, String message) {
        super(String.format("Token [%s]: %s", token, message));
    }
}
