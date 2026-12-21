package com.springedge;

/** Bad input or settings, found before anything was sent. Always {@link ErrorKind#INVALID}. */
public class ValidationException extends SpringEdgeException {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message, ErrorKind.INVALID, null, null, message, null, null);
    }
}
