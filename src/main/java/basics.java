import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.AbstractBehavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.Receive;

// The AbstractBehaviour needs to have a type of message defined
public class basics extends AbstractBehavior<basics.Command>{
    interface Command{

    }

    // an enum is basically, from what I remember, a fancy way of having specific keywords be treated as integers
    // (literally linked), so that they can be easily parsed for being keywords (horrible explanation).
    // Why this has the public enum SayHello with INSTANCE, or how an enum implements an interface... is beyond me
    // TODO: FIGURE THIS OUT
    public enum SayHello implements Command {
        INSTANCE
    }

    // All messages are immutable (can not be changed after being made)
    // Looking at how the Command interface has been use, and seeing that somehow `basics` is inheriting AbstractBehaviour
    // which takes in `basics` own interface, I presume that this has something to do with allowing the messsages to
    // actually be parsed.
    public static class ChangeMessage implements Command{
        public final String newMessage;
        public ChangeMessage(String newMessage){
            this.newMessage = newMessage;
        }
    }

    // Factory method
    public static Behavior<Command> create(){
        return Behaviors.setup(context -> new basics(context)); // passes the context to the constructor
        // .setup() provides the context, and then we return the actual thing
    }

    // Default message, so that that ChangeMessage doesn't need to be called
    private String message = "Hello World" +  this.getClass();


    private basics(ActorContext<Command> context){
            super(context);
    }
    // Logic triggered when a message received
    @Override
    public Receive<Command> createReceive(){
        // A handler is needed for each message type
        return newReceiveBuilder()
                .onMessageEquals(SayHello.INSTANCE, this::onSayHello) // Provides the exact message content to look for, and then runs the function
                .onMessage(ChangeMessage.class, this::onChangeMessage)
                .build();
    }

    private Behavior<Command> onChangeMessage(ChangeMessage changeMessage) {
        message = changeMessage.newMessage;
        return this;
    }

    private Behavior<Command> onSayHello(){
        System.out.println(message);
        return this; // Since the behaviour is not switching, return the same behaviour
    }
}