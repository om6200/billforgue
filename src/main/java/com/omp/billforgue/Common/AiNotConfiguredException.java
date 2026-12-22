package com.omp.billforgue.Common;

public class AiNotConfiguredException extends RuntimeException {

    public AiNotConfiguredException() {
        super("AI feature is not configured");
    }
}
