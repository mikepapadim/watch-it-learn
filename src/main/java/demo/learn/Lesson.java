package demo.learn;

import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;

import ai.beestream.jitnn.F;
import ai.beestream.jitnn.Grad;
import ai.beestream.jitnn.Tensor;
import ai.beestream.jitnn.io.StateDict;
import ai.beestream.jitnn.nn.optim.Adam;

/** Two networks learn the same picture. Belongs to one thread: jitNN records what a thread computes. */
final class Lesson implements AutoCloseable {

    static final int SIDE = 256; // of the picture
    static final int NEURONS = 8; // shown of each layer
    static final int TILE = 48; // side of what a neuron shows
    private static final int BATCH = 16384;
    private static final float RATE = 4e-4f;

    private final Network waves = new Network(true, 60);
    private final Network plain = new Network(false, 0);
    private final List<Tensor> weights = Stream.concat(waves.parameters().stream(), plain.parameters().stream()).toList();
    private final SplittableRandom random = new SplittableRandom(7);
    private final Adam optimizer = new Adam(weights, RATE);
    private final StateDict fresh = copy(optimizer.stateDict()); // before the first step
    private float[] picture = new float[3 * SIDE * SIDE];
    private int steps;
    private float wavesError = 1;
    private float plainError = 1;

    /** A state that later steps do not change: that of the optimizer shares its memory. */
    private static StateDict copy(StateDict state) {
        var copy = new StateDict();
        for (String name : state.tensorNames()) {
            copy.put(name, Tensor.of(state.tensor(name).toFloatArray(), state.shape(name)));
        }
        for (String name : state.valueNames()) {
            copy.put(name, state.value(name));
        }
        return copy;
    }

    /** @param colours red, green and blue of each pixel, a byte each @param forget starts from nothing */
    void show(byte[] colours, boolean forget) {
        var next = new float[3 * SIDE * SIDE];
        for (int i = 0; i < next.length; i++) {
            next[i] = (colours[i] & 255) / 127.5f - 1;
        }
        picture = next;
        if (forget) {
            restart();
        }
    }

    void restart() {
        restart(random.nextLong());
    }

    void restart(long seed) {
        waves.restart(seed);
        plain.restart(seed);
        optimizer.loadStateDict(fresh); // a new optimizer would need a new plan for the GPU
        steps = 0;
        wavesError = plainError = 1;
    }

    // tag::learning[]
    /** Looks at some thousand pixels, compares, and corrects every weight a little. */
    void learn() {
        var places = new float[2 * BATCH];
        var colours = new float[3 * BATCH];
        for (int i = 0; i < BATCH; i++) {
            int x = random.nextInt(SIDE);
            int y = random.nextInt(SIDE);
            places[2 * i] = middle(x);
            places[2 * i + 1] = middle(y);
            System.arraycopy(picture, 3 * (y * SIDE + x), colours, 3 * i, 3);
        }
        Tensor where = Tensor.of(places, BATCH, 2);
        Tensor right = Tensor.of(colours, BATCH, 3);
        Tensor first = F.mseLoss(waves.forward(where), right);
        Tensor second = F.mseLoss(plain.forward(where), right);
        first.add(second).backward();
        optimizer.setLearningRate(RATE * (float) Math.max(0.1, Math.pow(0.5, steps / 700.0))); // smaller steps when it is nearly right
        optimizer.step();
        float[] errors = Tensor.cat(0, first.reshape(1), second.reshape(1)).toFloatArray(); // now it all runs, as one GPU plan
        optimizer.zeroGrad();
        // end::learning[]
        steps++;
        float keep = steps < 20 ? 0.5f : 0.95f;
        wavesError = keep * wavesError + (1 - keep) * errors[0];
        plainError = keep * plainError + (1 - keep) * errors[1];
    }

    private static float middle(int pixel) {
        return (2 * pixel + 1f) / SIDE - 1;
    }

    /** Asks a network for the colours of a square: its left, its top and its side, where the whole picture is 0, 0, 1. */
    byte[] paint(boolean withWaves, float left, float top, float size) {
        Tensor places = square(SIDE, left, top, size);
        return bytes(Grad.inference(() -> (withWaves ? waves : plain).forward(places)).toFloatArray());
    }

    /** Some neurons of the first three layers, tile after tile, one byte a dot. */
    byte[] neurons() {
        Tensor places = square(TILE, 0, 0, 1);
        float[] said = Grad.inference(() -> {
            Tensor[] layers = waves.layers(places);
            return Tensor.cat(1, layers[0].narrow(1, 0, NEURONS), layers[1].narrow(1, 0, NEURONS), layers[2].narrow(1, 0, NEURONS)).permute(1, 0);
        }).toFloatArray();
        return bytes(said);
    }

    private static Tensor square(int dots, float left, float top, float size) {
        var places = new float[2 * dots * dots];
        for (int i = 0; i < dots * dots; i++) {
            places[2 * i] = 2 * (left + size * (i % dots + 0.5f) / dots) - 1;
            places[2 * i + 1] = 2 * (top + size * (i / dots + 0.5f) / dots) - 1;
        }
        return Tensor.of(places, dots * dots, 2);
    }

    private static byte[] bytes(float[] values) {
        var bytes = new byte[values.length];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) (127.5f * (Math.clamp(values[i], -1, 1) + 1) + 0.5f);
        }
        return bytes;
    }

    int steps() {
        return steps;
    }

    /** Decibels: every 10 more are a tenth of the error. Above 30, most eyes see no difference. */
    static double quality(float error) {
        return 10 * Math.log10(4 / Math.max(error, 1e-9));
    }

    double wavesQuality() {
        return quality(wavesError);
    }

    double plainQuality() {
        return quality(plainError);
    }

    long parameters() {
        return waves.parameterCount();
    }

    @Override
    public void close() {
        waves.close();
        plain.close();
    }
}
