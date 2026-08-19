import akka.actor.typed.ActorSystem; // THE TYPED PORTION IS IMPORTANT FOR SOME REASON?????!?!??!?!??!

public class basicsApp {
    public static void main(String[] args){
      ActorSystem<basics.Command> system =  ActorSystem.create(basics.create(), "system"); // An ActorSystem is required to run actors. It takes a root behaviour and a name for the system
    system.tell(basics.SayHello.INSTANCE);
    system.tell(basics.SayHello.INSTANCE);
    system.tell(new basics.ChangeMessage("Hello Actors!"));
    system.tell(basics.SayHello.INSTANCE);
    system.tell(basics.SayHello.INSTANCE);
    for(int i = 0; i <10000000; i ++){
        system.tell(basics.SayHello.INSTANCE);
    }
    }
}
