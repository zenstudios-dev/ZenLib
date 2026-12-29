package com.zenstudios.zenlib.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a public ZenLib API type, method, or field as experimental.
 *
 * <p>Experimental APIs are available for early adoption and validation, but their signatures or
 * behavioral contracts may still evolve in {@code 0.x} minor releases before being promoted to
 * stable status in ZenLib {@code 1.0.0}.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({
  ElementType.TYPE,
  ElementType.METHOD,
  ElementType.CONSTRUCTOR,
  ElementType.FIELD,
  ElementType.PACKAGE
})
public @interface ExperimentalApi {}
