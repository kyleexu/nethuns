package com.gantenx.nethuns.live;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

@Slf4j
public abstract class ReconnectingSocket {

    private static final OkHttpClient HTTP = new OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MILLISECONDS).build();

    private final String name;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private volatile WebSocket socket;
    private volatile Thread worker;

    protected ReconnectingSocket(String name) {
        this.name = name;
    }

    public synchronized void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, name);
        worker.setDaemon(true);
        worker.start();
    }

    public synchronized void stop() {
        running.set(false);
        WebSocket current = socket;
        if (current != null) {
            current.close(1000, "stop");
        }
        Thread currentWorker = worker;
        if (currentWorker != null) {
            currentWorker.interrupt();
            if (currentWorker != Thread.currentThread()) {
                try {
                    currentWorker.join(5000L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                if (currentWorker.isAlive()) {
                    log.warn("{} worker did not stop", name);
                }
            }
            worker = null;
        }
    }

    protected abstract String url();

    protected abstract void onOpen(WebSocket webSocket);

    protected abstract void onText(WebSocket webSocket, String text);

    protected OkHttpClient httpClient() {
        return HTTP;
    }

    protected void onClosed() {}

    private void loop() {
        long delay = 1000L;
        while (running.get()) {
            final Object lock = new Object();
            final long startedAt = System.currentTimeMillis();
            final AtomicBoolean opened = new AtomicBoolean(false);
            final AtomicBoolean closed = new AtomicBoolean(false);
            Request request = new Request.Builder().url(url()).build();
            socket = httpClient().newWebSocket(request, new WebSocketListener() {
                @Override
                public void onOpen(WebSocket webSocket, Response response) {
                    opened.set(true);
                    log.info("{} connected to {}", name, url());
                    ReconnectingSocket.this.onOpen(webSocket);
                }

                @Override
                public void onMessage(WebSocket webSocket, String text) {
                    try {
                        ReconnectingSocket.this.onText(webSocket, text);
                    } catch (RuntimeException e) {
                        log.warn("{} dropped a message: {}", name, e.toString());
                    }
                }

                @Override
                public void onClosing(WebSocket webSocket, int code, String reason) {
                    webSocket.close(code, reason);
                }

                @Override
                public void onClosed(WebSocket webSocket, int code, String reason) {
                    log.info("{} closed: {} {}", name, code, reason);
                    ReconnectingSocket.this.onClosed();
                    closed.set(true);
                    notifyLock(lock);
                }

                @Override
                public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                    log.warn("{} failed: {}", name, t.getMessage());
                    ReconnectingSocket.this.onClosed();
                    closed.set(true);
                    notifyLock(lock);
                }
            });
            synchronized (lock) {
                while (running.get() && !closed.get()) {
                    try {
                        lock.wait(1000L);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        running.set(false);
                    }
                }
            }
            socket = null;
            if (!running.get()) {
                break;
            }
            // Only a connection that stayed up resets the backoff, so flapping cannot hammer the server.
            if (opened.get() && System.currentTimeMillis() - startedAt > 30_000L) {
                delay = 1000L;
            }
            sleep(delay);
            delay = Math.min(delay * 2, 15000L);
        }
    }

    private static void notifyLock(Object lock) {
        synchronized (lock) {
            lock.notifyAll();
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
