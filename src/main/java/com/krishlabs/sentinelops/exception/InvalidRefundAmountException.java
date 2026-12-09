package com.krishlabs.sentinelops.exception;

public class InvalidRefundAmountException extends RuntimeException {

    public InvalidRefundAmountException(String message) {
        super(message);
    }
}
