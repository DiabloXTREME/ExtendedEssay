package com.ee;

/**
 * Thrown by a request handler (platform thread, virtual thread, or actor)
 * when it reads a request that the wrk2 failure-injection Lua script marked
 * as a failure. Left uncaught on purpose: it's what actually crashes the
 * handling unit (kills the {@code Thread}, or trips the actor's supervisor).
 */
public class SimulatedFailureException extends RuntimeException {
    public SimulatedFailureException(String message) {
        super(message);
    }
}
