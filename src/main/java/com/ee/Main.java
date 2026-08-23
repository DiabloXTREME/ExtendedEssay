package com.ee;


import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

import java.net.UnknownHostException;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public enum state{WARMUP, RUNNING, COOLDOWN, FINISHING};
    public enum typeOfTest{CPU, LATENCY, FAULT};
    static void main(String[] args) {
        try {
            ThreadTest CPU_Test = new ThreadTest(typeOfTest.CPU, 5);
            CPU_Test.run();
        } catch (UnknownHostException e) {
            throw new RuntimeException(e);
        }
    }
}
