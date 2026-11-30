package com.sbms.service;

public class DuplicateBusinessEmailException extends RuntimeException {
    public DuplicateBusinessEmailException() {
        super("A business account already uses this email");
    }
}
