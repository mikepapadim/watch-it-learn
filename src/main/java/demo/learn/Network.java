package demo.learn;

import java.util.SplittableRandom;

import ai.beestream.jitnn.Tensor;
import ai.beestream.jitnn.nn.Linear;
import ai.beestream.jitnn.nn.Module;

/** Knows one picture by heart. Asked for a place, it answers with the colour there; it holds no pixels. */
final class Network extends Module {

    static final int WIDTH = 256;

    private final boolean waves;
    private final float pitch; // how fine the waves of the first layer are
    // tag::network[]
    private final Linear place = child(new Linear(2, WIDTH, 1));
    private final Linear second = child(new Linear(WIDTH, WIDTH, 2));
    private final Linear third = child(new Linear(WIDTH, WIDTH, 3));
    private final Linear fourth = child(new Linear(WIDTH, WIDTH, 4));
    private final Linear colour = child(new Linear(WIDTH, 3, 5));

    /** From places (x and y, from -1 to 1) to colours (red, green and blue, from -1 to 1). */
    @Override
    public Tensor forward(Tensor places) {
        return colour.forward(layers(places)[3]);
    }

    /** What the neurons of each layer say about the places. */
    Tensor[] layers(Tensor places) {
        Tensor a = bend(place.forward(places), pitch);
        Tensor b = bend(second.forward(a), 30);
        Tensor c = bend(third.forward(b), 30);
        return new Tensor[] {a, b, c, bend(fourth.forward(c), 30)};
    }

    /** All that differs between the two networks. */
    private Tensor bend(Tensor x, float pitch) {
        return waves ? x.mul(pitch).sin() : x.relu();
    }
    // end::network[]

    Network(boolean waves, float pitch) {
        this.waves = waves;
        this.pitch = pitch;
        restart(1);
    }

    /** Forgets everything. */
    void restart(long seed) {
        var random = new SplittableRandom(seed);
        for (Tensor weight : parameters()) {
            var values = new float[weight.numel()];
            int in = weight.rank() == 1 ? WIDTH : weight.numel() == 2 * WIDTH ? 2 : WIDTH;
            // waves: as in the paper on SIREN. Plain: as He and others recommend for ReLU, and biases as in PyTorch
            double bound = !waves ? weight.rank() == 1 ? 1 / Math.sqrt(2) : Math.sqrt(6.0 / in) : in == 2 ? 0.5 : Math.sqrt(6.0 / in) / 30;
            for (int i = 0; i < values.length; i++) {
                values[i] = (float) random.nextDouble(-bound, bound);
            }
            weight.copyFrom(values);
        }
    }
}
