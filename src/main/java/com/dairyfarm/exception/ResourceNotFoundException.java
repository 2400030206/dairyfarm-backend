package com.dairyfarm.exception;

public class ResourceNotFoundException extends ApiException {
    public ResourceNotFoundException(String resource) {
        super(404, resource + " not found");
    }
}
