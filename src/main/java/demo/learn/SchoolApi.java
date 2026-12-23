package demo.learn;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

@Path("/api")
public class SchoolApi {

    public record Server(String version, int java, long pid, long startMillis) {
    }

    private static volatile long startMillis;

    @Inject
    School school;

    @ConfigProperty(name = "quarkus.http.port")
    int port;

    void started(@Observes StartupEvent event) {
        startMillis = System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().getStartTime();
        var log = Logger.getLogger("Quarkus");
        log.infof("Quarkus %s is running on Java %d, started in %d ms", server().version(), server().java(), startMillis);
        log.infof("open http://localhost:%d", port);
    }

    @GET
    @Path("/server")
    public Server server() {
        return new Server(Quarkus.class.getPackage().getImplementationVersion(), Runtime.version().feature(), ProcessHandle.current().pid(), startMillis);
    }

    @GET
    @Path("/status")
    public School.Status status() {
        return school.status();
    }

    /** @param keep the networks go on from what they know, as for the next picture of a camera */
    @POST
    @Path("/picture")
    @Consumes("application/octet-stream")
    public Response picture(byte[] colours, @QueryParam("keep") boolean keep) {
        if (colours.length != 3 * Lesson.SIDE * Lesson.SIDE) {
            return Response.status(400).build();
        }
        school.wish(lesson -> lesson.show(colours, !keep));
        return Response.noContent().build();
    }

    /** The code that the page shows. */
    @GET
    @Path("/code")
    public Map<String, String> code() throws IOException {
        return Map.of("network", source("Network", "network"), "learning", source("Lesson", "learning"));
    }

    /** The part of a source file between two marks. */
    private static String source(String file, String part) throws IOException {
        try (var in = SchoolApi.class.getResourceAsStream("/code/" + file + ".java")) {
            String source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            source = source.substring(source.indexOf('\n', source.indexOf("// tag::" + part)) + 1, source.indexOf("// end::" + part));
            return source.stripTrailing().stripIndent();
        }
    }
}
