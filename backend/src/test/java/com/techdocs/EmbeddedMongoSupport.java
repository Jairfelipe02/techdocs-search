package com.techdocs;

import org.springframework.test.context.DynamicPropertyRegistry;

import de.flapdoodle.embed.mongo.commands.ServerAddress;
import de.flapdoodle.embed.mongo.distribution.Version;
import de.flapdoodle.embed.mongo.transitions.Mongod;
import de.flapdoodle.embed.mongo.transitions.RunningMongodProcess;
import de.flapdoodle.reverse.TransitionWalker;

/**
 * Levanta un MongoDB real embebido (una sola vez por JVM) para las pruebas de integración.
 * Evita depender de Docker o de un clúster externo.
 */
public final class EmbeddedMongoSupport {

    private static TransitionWalker.ReachedState<RunningMongodProcess> running;

    private EmbeddedMongoSupport() {
    }

    /** Registra la URI del Mongo embebido en el contexto de Spring. */
    public static synchronized void register(DynamicPropertyRegistry registry) {
        if (running == null) {
            running = Mongod.instance().start(Version.Main.V7_0);
            Runtime.getRuntime().addShutdownHook(new Thread(() -> running.close()));
        }
        ServerAddress address = running.current().getServerAddress();
        String uri = "mongodb://" + address.getHost() + ":" + address.getPort() + "/techdocs_test";
        registry.add("spring.data.mongodb.uri", () -> uri);
        registry.add("app.security.api-keys", () -> TestData.API_KEY);
    }
}
