package demo.learn;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;

import ai.beestream.jitnn.Backend;
import ai.beestream.jitnn.JitnnRuntime;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.jboss.logging.Logger;

/** Goes on with the lesson while somebody looks, and shows how far it is. One lesson for all pages. */
@ApplicationScoped
public class School {

    private static final Logger LOG = Logger.getLogger("Lesson");
    private static final long BETWEEN = 40_000_000; // ns of learning between two looks
    private static final int ENOUGH = 20_000; // steps

    /** @param millis for one step of both networks */
    public record Status(boolean ready, String problem, String device, double millis, int steps, long parameters) {
    }

    /** The part of the picture that the pages look at. */
    private record View(float left, float top, float size) {
    }

    private final ConcurrentLinkedQueue<Consumer<Lesson>> wishes = new ConcurrentLinkedQueue<>();
    private final CopyOnWriteArraySet<Consumer<byte[]>> watching = new CopyOnWriteArraySet<>();
    private volatile long gpuMillis;
    private volatile Status status = new Status(false, "", "", 0, 0, 0);
    private volatile View view = new View(0, 0, 1);
    private volatile boolean paused;
    private volatile boolean open = true;
    private Thread teacher;

    void start(@Observes StartupEvent event) {
        teacher = Thread.ofPlatform().name("teacher").daemon().start(() -> {
            try {
                teach();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable e) { // TornadoVM reports a missing GPU as an Error
                LOG.error("the lesson is over", e);
                status = new Status(false, String.valueOf(e.getMessage()), "", 0, 0, 0);
            }
        });
    }

    void stop(@Observes ShutdownEvent event) throws InterruptedException {
        open = false;
        if (teacher != null) {
            teacher.join(2000);
        }
    }

    private void teach() throws Exception {
        long begin = System.nanoTime();
        try (var lesson = new Lesson()) {
            lesson.learn(); // compiles learning, painting and looking at neurons for the GPU; later ones replay it
            look(lesson, 0);
            lesson.restart();
            String device = JitnnRuntime.backend() != Backend.TORNADO ? "CPU, slowly: jitNN found no GPU" : JitnnRuntime.onMetal() ? "GPU (Metal)" : JitnnRuntime.onCuda() ? "GPU (CUDA)" : "GPU";
            gpuMillis = Start.millis();
            LOG.infof("the networks are on the %s after %d ms", device, (System.nanoTime() - begin) / 1_000_000);
            double millis = 0;
            int looks = 0;
            status = new Status(true, "", device, 0, 0, lesson.parameters());
            while (open) {
                for (var wish = wishes.poll(); wish != null; wish = wishes.poll()) {
                    wish.accept(lesson);
                }
                if (watching.isEmpty()) {
                    Thread.sleep(50);
                    continue;
                }
                long start = System.nanoTime();
                if (!paused && lesson.steps() < ENOUGH) {
                    int before = lesson.steps();
                    // the first steps change the most: look after each
                    int most = Math.max(1, before / 10);
                    while (lesson.steps() - before < most && System.nanoTime() - start < BETWEEN) {
                        lesson.learn();
                    }
                    double took = (System.nanoTime() - start) / 1e6 / (lesson.steps() - before);
                    millis = millis == 0 ? took : millis + 0.1 * (took - millis);
                } else {
                    Thread.sleep(30);
                }
                byte[] look = look(lesson, looks++);
                watching.forEach(page -> page.accept(look));
                status = new Status(true, "", device, millis, lesson.steps(), lesson.parameters());
            }
        }
    }

    /** Steps and the quality of both networks, then what the waves painted, what the plain network painted, and now and then the neurons. */
    private byte[] look(Lesson lesson, int number) {
        View now = view;
        byte[] waves = lesson.paint(true, now.left, now.top, now.size);
        byte[] plain = lesson.paint(false, now.left, now.top, now.size);
        byte[] neurons = number % 3 == 0 ? lesson.neurons() : new byte[0];
        return ByteBuffer.allocate(12 + waves.length + plain.length + neurons.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(lesson.steps()).putFloat((float) lesson.wavesQuality()).putFloat((float) lesson.plainQuality())
                .put(waves).put(plain).put(neurons).array();
    }

    void wish(Consumer<Lesson> wish) {
        if (wishes.size() < 20) {
            wishes.add(wish);
        }
    }

    void view(float left, float top, float size) {
        float part = Math.clamp(size, 0.01f, 1);
        view = new View(Math.clamp(left, 0, 1 - part), Math.clamp(top, 0, 1 - part), part);
    }

    void pause(boolean on) {
        paused = on;
    }

    void watch(Consumer<byte[]> page) {
        watching.add(page);
    }

    void leave(Consumer<byte[]> page) {
        watching.remove(page);
    }

    /** From the start of the JVM to the first result of the network; 0 until then. */
    long gpuMillis() {
        return gpuMillis;
    }

    Status status() {
        return status;
    }
}
