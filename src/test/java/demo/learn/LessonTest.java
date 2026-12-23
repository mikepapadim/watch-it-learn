package demo.learn;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import javax.imageio.ImageIO;

import ai.beestream.jitnn.Backend;
import ai.beestream.jitnn.JitnnRuntime;
import org.junit.jupiter.api.Test;

/** Runs where the demo runs: on the GPU if there is one. */
class LessonTest {

    static byte[] picture(String name) throws IOException {
        try (var in = LessonTest.class.getResourceAsStream("/META-INF/resources/pictures/" + name + ".jpg")) {
            var image = ImageIO.read(in);
            var bytes = new byte[3 * Lesson.SIDE * Lesson.SIDE];
            int step = image.getWidth() / Lesson.SIDE;
            for (int i = 0; i < Lesson.SIDE * Lesson.SIDE; i++) {
                int colour = image.getRGB(i % Lesson.SIDE * step, i / Lesson.SIDE * step);
                for (int c = 0; c < 3; c++) {
                    bytes[3 * i + c] = (byte) (colour >> 16 - 8 * c);
                }
            }
            return bytes;
        }
    }

    /** Of a painted picture, measured pixel by pixel and not by the lesson itself. */
    private static double quality(byte[] painted, byte[] picture) {
        double sum = 0;
        for (int i = 0; i < picture.length; i++) {
            double d = ((painted[i] & 255) - (picture[i] & 255)) / 127.5;
            sum += d * d;
        }
        return Lesson.quality((float) (sum / picture.length));
    }

    @Test
    void wavesLearnThePictureAndBeatThePlainNetwork() throws IOException {
        for (String name : new String[] {"wave", "night", "earth"}) {
            try (var lesson = new Lesson()) {
                byte[] picture = picture(name);
                lesson.show(picture, true);
                long start = 0;
                for (int i = 0; i < 1000; i++) {
                    if (i == 100) {
                        start = System.nanoTime();
                    }
                    lesson.learn();
                }
                double millis = (System.nanoTime() - start) / 900e6;
                double waves = quality(lesson.paint(true, 0, 0, 1), picture);
                double plain = quality(lesson.paint(false, 0, 0, 1), picture);
                System.out.printf("%s: waves %.1f dB, plain %.1f dB after 1000 steps of %.2f ms%n", name, waves, plain, millis);
                assertTrue(waves > 20 && waves > plain + 3, name + ": waves " + waves + " dB, plain " + plain + " dB");
                assertEquals(waves, lesson.wavesQuality(), 2);
            }
        }
    }

    @Test
    void restartForgets() throws IOException {
        try (var lesson = new Lesson()) {
            byte[] picture = picture("earth");
            lesson.show(picture, true);
            for (int i = 0; i < 200; i++) {
                lesson.learn();
            }
            double before = quality(lesson.paint(true, 0, 0, 1), picture);
            lesson.restart();
            assertEquals(0, lesson.steps());
            assertTrue(quality(lesson.paint(true, 0, 0, 1), picture) < before - 5);
        }
    }

    /** Nothing of the first lesson may help or hurt the next one. */
    @Test
    void aRestartIsAsGoodAsNew() throws IOException {
        try (var lesson = new Lesson()) {
            lesson.show(picture("wave"), true);
            var results = new double[3];
            for (int r = 0; r < results.length; r++) {
                lesson.restart(5);
                for (int i = 0; i < 200; i++) {
                    lesson.learn();
                }
                results[r] = lesson.wavesQuality();
            }
            System.out.printf("three lessons from the same start: %.2f, %.2f, %.2f dB%n", results[0], results[1], results[2]);
            assertEquals(results[0], results[1], 0.5);
            assertEquals(results[0], results[2], 0.5);
        }
    }

    @Test
    void theGpuAgreesWithPlainJava() throws IOException {
        byte[] picture = picture("wave");
        double here = afterFewSteps(picture);
        double plain = JitnnRuntime.with(Backend.REFERENCE, () -> afterFewSteps(picture));
        assertEquals(plain, here, 0.05);
    }

    private static double afterFewSteps(byte[] picture) {
        try (var lesson = new Lesson()) {
            lesson.show(picture, true);
            for (int i = 0; i < 5; i++) {
                lesson.learn();
            }
            return lesson.wavesQuality();
        }
    }

    @Test
    void neuronsAreTiles() {
        try (var lesson = new Lesson()) {
            assertEquals(3 * Lesson.NEURONS * Lesson.TILE * Lesson.TILE, lesson.neurons().length);
            assertArrayEquals(lesson.neurons(), lesson.neurons());
        }
    }
}
