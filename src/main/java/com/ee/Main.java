package com.ee;


import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public enum state{WARMUP, RUNNING, COOLDOWN, FINISHING};
    public enum typeOfTest{CPU, LATENCY, FAULT};
    public static void main (String[] args) {
        ActorTest test = new ActorTest(typeOfTest.CPU, 10);
        System.out.println(test);
    }
}
