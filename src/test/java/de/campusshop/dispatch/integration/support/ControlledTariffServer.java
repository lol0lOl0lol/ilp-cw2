package de.campusshop.dispatch.integration.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Test scaffolding: an actual loopback HTTP listener with controlled tariff responses. */
public final class ControlledTariffServer implements AutoCloseable {
    private final HttpServer server;
    private final ExecutorService executor;
    private final List<String> requests = new CopyOnWriteArrayList<>();

    public ControlledTariffServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        executor = Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "controlled-tariff");
            thread.setDaemon(true);
            return thread;
        });
        server.setExecutor(executor);
        server.createContext("/tariffs/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            requests.add(exchange.getRequestMethod() + " " + path);
            String code = path.substring("/tariffs/".length());
            int status = code.equals("TRF-404") ? 404 : code.equals("TRF-503") ? 503 : 200;
            if (code.equals("TRF-SLOW")) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    exchange.close();
                    return;
                }
            }
            String fees = code.equals("TRF-ROUND") ? "1.23,0.01,0.00"
                    : code.equals("TRF-2") ? "6.00,2.00,0.15" : "4.50,1.20,0.10";
            String[] values = fees.split(",");
            String body = status == 200 ? """
                    {"tariffCode":"%s","serviceName":"Controlled service","baseFee":%s,
                     "pricePerKg":%s,"fuelSurchargeRate":%s,"transitDays":2,"extra":"ignored"}
                    """.formatted(code, values[0], values[1], values[2]) : "{\"error\":\"controlled\"}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            try {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (IOException disconnectedClient) {
                // A timed-out client can close its socket before the delayed response is sent.
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<String> requests() {
        return List.copyOf(requests);
    }

    public void clearRequests() {
        requests.clear();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
