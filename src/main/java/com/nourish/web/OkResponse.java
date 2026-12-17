package com.nourish.web;

/** The answer {"ok": true} that Python's write routes sent back. */
public record OkResponse(boolean ok) {

    public static final OkResponse TRUE = new OkResponse(true);
}
