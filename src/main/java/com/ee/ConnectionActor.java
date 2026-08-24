package com.ee;

import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Handles exactly one accepted socket, then stops. Mirrors what the
 * ThreadTest/VirtualTest handler does per-connection, except here a request
 * marked as a failure is "crashed" by letting the exception escape the
 * message handler - {@link ActorTest} supervises this behavior with
 * {@code SupervisorStrategy.stop()} so an uncaught throwable here actually
 * terminates the actor instead of Akka's default restart-on-failure.
 */
public class ConnectionActor extends AbstractBehavior<ConnectionActor.Command> {

    interface Command {
    }

    private static final class Start implements Command {
    }

    private final Socket socket;

    static Behavior<Command> create(Socket socket) {
        return Behaviors.setup(context -> new ConnectionActor(context, socket));
    }

    private ConnectionActor(ActorContext<Command> context, Socket socket) {
        super(context);
        this.socket = socket;
        context.getSelf().tell(new Start());
    }

    @Override
    public Receive<Command> createReceive() {
        return newReceiveBuilder()
                .onMessage(Start.class, this::onStart)
                .build();
    }

    private Behavior<Command> onStart(Start msg) throws IOException, InterruptedException {
        String request = RequestUtil.readRequest(socket);
        boolean failure = RequestUtil.isFailureRequest(request);
        Thread.sleep(5);

        // Respond before crashing so wrk2 still sees a completed request -
        // the actor dying afterwards is the point being measured.
        try {
            OutputStream out = socket.getOutputStream();
            String response =
                    "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: text/plain\r\n" +
                            "Content-Length: 2\r\n" +
                            "Connection: close\r\n" +
                            "\r\n" +
                            "OK";
            out.write(response.getBytes());
            out.flush();
        } finally {
            socket.close();
        }

        if (failure) {
            throw new SimulatedFailureException("Injected failure: crashing actor " + getContext().getSelf().path());
        }
        return Behaviors.stopped();
    }
}
