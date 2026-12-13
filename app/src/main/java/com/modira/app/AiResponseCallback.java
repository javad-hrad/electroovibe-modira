package com.modira.app;

public interface AiResponseCallback {
    void onToken(String token);
    void onComplete();
    void onError(String message);
}
