package com.nourish.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Marks a route that costs money to call (it asks the AI). RateLimitInterceptor limits these. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME) // keep the label while the app runs, so it can be read
public @interface RateLimited {}
