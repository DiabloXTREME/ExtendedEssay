package com.ee;

import akka.actor.Actor;

import java.net.UnknownHostException;

public class ActorTest extends Test{

    public ActorTest(Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        super("Actor", type, numberOfTests);
    }
    @Override
    public void runTest(int increment) {

    }

    @Override
    public void idle() {

    }

    @Override
    public void runWarmup() {

    }
}
