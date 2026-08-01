package com.recipemanagement.exception;

import java.util.UUID;

public class ConcurrentUpdateException extends RuntimeException {

    public ConcurrentUpdateException(UUID id) {
        super("Recipe [" + id + "] was modified by another request. "
              + "Fetch the latest version and retry.");
    }
}
