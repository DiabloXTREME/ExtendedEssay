package com.ee;

import akka.actor.typed.ActorSystem;
import akka.actor.typed.Behavior;
import akka.actor.typed.SupervisorStrategy;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.UnknownHostException;

/**
 * Akka-actor equivalent of {@link ThreadExp}/{@link VirtualExp}: one
 * {@link ConnectionActor} is spawned per accepted socket by a root guardian
 * actor. {@code ServerSocket.accept()} still blocks the calling (plain)
 * thread, same as the other two tests - only the per-connection handling is
 * done by actors, which is what's actually being compared.
 */
public class ActorExp extends Test {

    interface RootCommand {
    }

    private static final class HandleConnection implements RootCommand {
        final Socket socket;

        HandleConnection(Socket socket) {
            this.socket = socket;
        }
    }

    private static final class WarmupPing implements RootCommand {
    }

    private ActorSystem<RootCommand> system;

    public ActorExp(Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        super("Actor", type, numberOfTests);
    }

    @Override
    public void runTest(int minutes) throws IOException {
        ensureSystemStarted();
        ServerSocket server = new ServerSocket(getPort());
        long startTime = System.nanoTime();
        while (System.nanoTime() - startTime < minutes * 60_000_000_000L) {
            Socket socket = server.accept();
            system.tell(new HandleConnection(socket));
        }
    }

    @Override
    public void idle() {
        System.out.println("Idle");
    }

    @Override
    public void runWarmup() {
        ensureSystemStarted();
        for (int i = 0; i < 100; i++) {
            system.tell(new WarmupPing());
        }
    }

    private void ensureSystemStarted() {
        if (system == null) {
            system = ActorSystem.create(RootGuardian.create(), "actor-test-system");
        }
    }

    private static class RootGuardian extends AbstractBehavior<RootCommand> {
        private int childCounter = 0;

        static Behavior<RootCommand> create() {
            return Behaviors.setup(RootGuardian::new);
        }

        private RootGuardian(ActorContext<RootCommand> context) {
            super(context);
        }

        @Override
        public Receive<RootCommand> createReceive() {
            return newReceiveBuilder()
                    .onMessage(HandleConnection.class, this::onHandleConnection)
                    .onMessage(WarmupPing.class, msg -> Behaviors.same())
                    .build();
        }

        private Behavior<RootCommand> onHandleConnection(HandleConnection msg) {
            childCounter++;
            Behavior<ConnectionActor.Command> supervised =
                    Behaviors.supervise(ConnectionActor.create(msg.socket))
                            .onFailure(Throwable.class, SupervisorStrategy.stop());
            getContext().spawn(supervised, "connection-" + childCounter + "-" + System.nanoTime());
            return this;
        }
    }

    /**
     * Runs this experiment as a standalone process: {@code java -cp <classpath> com.ee.ActorExp <TYPE> <minutes>}.
     * Launched by {@link Benchmarker} pinned to specific cores via {@code taskset}.
     */
    public static void main(String[] args) throws Exception {
        Main.typeOfTest type = Main.typeOfTest.valueOf(args[0]);
        int minutes = Integer.parseInt(args[1]);

        ActorExp exp = new ActorExp(type, 1);
        long warmupStart = System.nanoTime();
        while (System.nanoTime() - warmupStart < exp.getWarmupSeconds() * 1_000_000_000L) {
            exp.runWarmup();
        }
        exp.runTest(minutes);
    }
}
