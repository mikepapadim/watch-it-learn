package demo.learn;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import io.quarkus.websockets.next.OnClose;
import io.quarkus.websockets.next.OnOpen;
import io.quarkus.websockets.next.OnTextMessage;
import io.quarkus.websockets.next.WebSocket;
import io.quarkus.websockets.next.WebSocketConnection;
import io.vertx.core.buffer.Buffer;
import jakarta.inject.Inject;

/** Sends the page what the networks paint, and takes where it looks. */
@WebSocket(path = "/lesson")
public class SchoolSocket {

    private static final Map<String, Consumer<byte[]>> PAGES = new ConcurrentHashMap<>();

    @Inject
    School school;

    @OnOpen
    void open(WebSocketConnection connection) {
        var busy = new AtomicBoolean();
        Consumer<byte[]> page = look -> {
            if (busy.compareAndSet(false, true)) { // a slow page misses some
                connection.sendBinary(Buffer.buffer(look)).subscribe().with(done -> busy.set(false), failed -> busy.set(false));
            }
        };
        PAGES.put(connection.id(), page);
        school.watch(page);
    }

    @OnClose
    void close(WebSocketConnection connection) {
        var page = PAGES.remove(connection.id());
        if (page != null) {
            school.leave(page);
        }
    }

    /** view left top size, where the whole picture is 0 0 1; pause 0 or 1; restart. */
    @OnTextMessage
    void act(String message) {
        String[] word = message.split(" ");
        try {
            switch (word[0]) {
                case "view" -> school.view(Float.parseFloat(word[1]), Float.parseFloat(word[2]), Float.parseFloat(word[3]));
                case "pause" -> school.pause(word[1].equals("1"));
                case "restart" -> school.wish(Lesson::restart);
                default -> {
                }
            }
        } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
            // not something that can be done
        }
    }
}
