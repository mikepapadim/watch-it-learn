# Watch It Learn

Give two neural networks the same picture and watch them learn it by heart. They have the same layers, the same number of neurons and
the same training. All that differs is how their neurons bend: one uses waves, the other the usual ReLU. One draws the foam on the Great
Wave, the other stays a blur.

It is all Java. The networks are built and trained with [jitNN](https://github.com/beestream-ai/jitNN) while you look.
[TornadoVM](https://github.com/beehive-lab/TornadoVM) compiles the training for the GPU when the program starts, and a
[Quarkus](https://quarkus.io) server puts it on a page.

![Two networks learn the Great Wave](media/watch-it-learn.gif)

[The same as a video](media/watch-it-learn.mp4)

## Run it

With [JBang](https://www.jbang.dev), without cloning anything:

```bash
jbang learn@mikepapadim/watch-it-learn
```

Or from a clone:

```bash
git clone https://github.com/mikepapadim/watch-it-learn && cd watch-it-learn
jbang learn
```

Then open http://localhost:8089. There is nothing to download but the libraries: the networks start out knowing nothing. TornadoVM
comes from Maven Central; there is no SDK to install.

You need Linux x86-64, an NVIDIA GPU and its driver, and the CUDA toolkit 12.6 or newer. JBang fetches JDK 25 if you do not have it.

**Mac:** the Metal driver for Apple silicon is included, but nobody has run this demo on a Mac yet.
[MAC_TESTING.md](MAC_TESTING.md) lists what is left to test.

`PORT` changes the port. The server listens on localhost only, and your pictures stay on your machine.

### Start faster with Leyden

```bash
./run.sh
```

The first run builds the demo and records an [AOT cache](https://openjdk.org/jeps/514). Later runs start from that cache. It needs
JDK 25 on the `PATH` or in `JAVA_HOME`. `./run.sh --plain` starts without the cache.

| Median of 5 starts, RTX 3070, JDK 25.0.2 | Without | With |
|---|---:|---:|
| The page answers | 519 ms | 152 ms |
| The networks learn on the GPU | 3.4 s | 2.5 s |

The page shows these times for its own start. The kernels are still compiled for the GPU at each start; the cache does not cover them.

## Try

1. **Scroll into the picture.** The network is asked for places between the dots it learned from, so there are no pixels, only what it
   makes up in between.
2. **Drop your own picture on the page**, or press **Camera**: the networks keep learning while the picture changes.
3. **Look at the neurons.** In the first layer each one is a plain wave. Two layers later they fit the picture.
4. **Press "Forget everything"** and watch the first second again.
5. **Show the code.** The network and its training step.

## How it works

```
a place (x, y) ─> 4 layers of 256 neurons ─> a colour (red, green, blue)
```

1. **The network is the picture.** It takes a place and answers with the colour there. Asked for every place, it paints the whole picture.
2. **It learns by guessing.** Each step picks 16,384 dots, compares the guessed colours with the real ones and corrects all weights a little.
3. **Waves make the difference.** A network of ReLU neurons learns coarse shapes long before fine ones. With sines in their
   place, and starting weights to match, it learns both. This is [SIREN](https://arxiv.org/abs/2006.09661) by Sitzmann and others (2020).

The curve shows the quality in decibels (PSNR): every 6 dB halve the error.

jitNN does not run a layer when it is called. It records the operations and compiles the forward pass, the backward pass and the Adam step
into one TornadoVM task graph; every later step replays that graph. The network is
[one file](src/main/java/demo/learn/Network.java).

## Pictures and license

All three pictures are in the public domain: *Under the Wave off Kanagawa* by Hokusai, *The Starry Night* by Van Gogh and *The Blue
Marble* by NASA, from Wikimedia Commons. The code is under the [Apache License 2.0](LICENSE).

See also [Finish My Doodle](https://github.com/mikepapadim/finish-my-doodle): a network that finishes your drawings.
