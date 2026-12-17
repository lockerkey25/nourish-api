package com.nourish.image;

/**
 * The uploaded file cannot be used as a photo. The message is shown to staff, so it matches
 * Python's InvalidImage word for word. The route turns it into a 400.
 */
public class InvalidImageException extends RuntimeException {

    public InvalidImageException(String message) {
        super(message);
    }
}
