package com.omp.billforgue.Common;

public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(Throwable cause) {
        super("AI service unavailable", cause);
    }
}
