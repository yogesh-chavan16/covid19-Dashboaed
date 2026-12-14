package com.example.coviddashboard.service;

public class DataSourceUnavailableException extends RuntimeException {

    public DataSourceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataSourceUnavailableException(String message) {
        super(message);
    }
}
